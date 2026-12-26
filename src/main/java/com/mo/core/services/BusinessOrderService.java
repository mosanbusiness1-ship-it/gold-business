package com.mo.core.services;

import com.mo.auth.User;
import com.mo.core.dtos.orders.*;
import com.mo.core.enums.*;
import com.mo.core.events.OrderNotificationEvent;
import com.mo.core.model.auctions.Auction;
import com.mo.core.model.needs.AbstractUserNeed;
import com.mo.core.model.orders.*;
import com.mo.core.model.organisations.Organisation;
import com.mo.core.model.products.AbstractProduct;
import com.mo.core.repositories.jpa.*;
import com.mo.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class BusinessOrderService {
    private final BusinessOrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final OrganisationRepository organisationRepository;
    private final UserNeedRepository needRepository;
    private final AuctionRepository auctionRepository;
    private final OrganisationMemberRepository organisationMemberRepository;
    private final OrganisationBillingService billingService;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public BusinessOrder createOrder(Long buyerId, CreateOrderRequest request) {
        User buyer = userRepository.findById(buyerId).orElseThrow(() -> new IllegalArgumentException("Acheteur introuvable"));
        if (request.getItems() == null || request.getItems().isEmpty()) {
            throw new IllegalArgumentException("Une commande doit contenir au moins un produit");
        }

        Organisation organisation = null;
        if (request.getOrganisation_id() != null) {
            organisation = organisationRepository.findById(request.getOrganisation_id())
                    .orElseThrow(() -> new IllegalArgumentException("Organisation introuvable"));
        }

        AbstractUserNeed need = null;
        if (request.getNeed_id() != null) {
            need = needRepository.findById(request.getNeed_id())
                    .orElseThrow(() -> new IllegalArgumentException("Besoin introuvable"));
        }

        Auction auction = null;
        if (request.getAuction_id() != null) {
            auction = auctionRepository.findById(request.getAuction_id())
                    .orElseThrow(() -> new IllegalArgumentException("Enchère introuvable"));
            if (need == null) {
                need = auction.getNeed();
            } else if (!Objects.equals(need.getId(), auction.getNeed().getId())) {
                throw new IllegalArgumentException("Le besoin ne correspond pas à cette enchère");
            }
        }

        Map<Long, AbstractProduct> products = new LinkedHashMap<>();
        Set<User> sellers = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        com.mo.core.enums.Currency currency = null;

        for (OrderItemRequest itemRequest : request.getItems()) {
            if (itemRequest.getQuantity() <= 0) {
                throw new IllegalArgumentException("La quantité doit être supérieure à zéro");
            }
            AbstractProduct product = productRepository.findById(itemRequest.getProduct_id())
                    .orElseThrow(() -> new IllegalArgumentException("Produit introuvable: " + itemRequest.getProduct_id()));
            if (!product.isEnabled()) {
                throw new IllegalStateException("Le produit est indisponible: " + product.getId());
            }
            if (itemRequest.getQuantity() > product.getQuantity()) {
                throw new IllegalStateException("Stock insuffisant pour le produit: " + product.getId());
            }
            if (Objects.equals(product.getOwner().getId(), buyerId)) {
                throw new IllegalArgumentException("Un utilisateur ne peut pas commander son propre produit");
            }
            if (auction != null && !auction.getProducts().contains(product)) {
                throw new IllegalArgumentException("Le produit ne participe pas à cette enchère");
            }
            if (organisation != null && !organisation.getProducts().contains(product)) {
                throw new IllegalArgumentException("Le produit ne participe pas à cette organisation");
            }

            if (currency == null) {
                currency = product.getCurrency();
            } else if (currency != product.getCurrency()) {
                throw new IllegalArgumentException("Tous les produits doivent utiliser la même devise");
            }

            sellers.add(product.getOwner());
            products.put(product.getId(), product);
            total = total.add(product.getPrice().multiply(BigDecimal.valueOf(itemRequest.getQuantity())));
        }

        if (sellers.size() != 1) {
            throw new IllegalArgumentException("Tous les produits d'une commande doivent appartenir au même vendeur");
        }

        BusinessOrder order = BusinessOrder.builder()
                .buyer(buyer)
                .seller(sellers.iterator().next())
                .organisation(organisation)
                .need(need)
                .auction(auction)
                .totalAmount(total)
                .currency(currency)
                .status(OrderStatus.CREATED)
                .build();

        for (OrderItemRequest itemRequest : request.getItems()) {
            AbstractProduct product = products.get(itemRequest.getProduct_id());
            BigDecimal totalPrice = product.getPrice().multiply(BigDecimal.valueOf(itemRequest.getQuantity()));
            order.addItem(OrderItem.builder()
                    .product(product)
                    .quantity(itemRequest.getQuantity())
                    .unitPrice(product.getPrice())
                    .totalPrice(totalPrice)
                    .build());
        }
        BusinessOrder savedOrder = orderRepository.save(order);
        publishOrderNotification(savedOrder, "ORDER_CREATED", null, true, true, false);
        return savedOrder;
    }

    @Transactional
    public BusinessOrder markPaymentReceived(Long orderId, Long buyerId) {
        BusinessOrder order = findOrder(orderId);
        requireBuyer(order, buyerId);
        requireCancellableAndNotPaid(order);

        order.setStatus(OrderStatus.AWAITING_CONFIRMATION);
        ensureBuyerConfirmation(order, buyerId, PaymentConfirmationStatus.CONFIRMED);
        ensureSellerConfirmation(order, order.getSeller().getId());
        if (order.getOrganisation() != null) {
            ensureOrganisationConfirmation(order, order.getOrganisation().getId());
        }
        evaluatePaid(order);
        BusinessOrder savedOrder = orderRepository.save(order);
        publishOrderNotification(savedOrder, "PAYMENT_DECLARED", null, true, true, true);
        return savedOrder;
    }

    @Transactional
    public BusinessOrder confirmPayment(Long orderId, Long actorId, PaymentPartyType partyType, String reason) {
        BusinessOrder order = findOrder(orderId);
        if (order.getStatus() == OrderStatus.PAID) {
            if (partyType == PaymentPartyType.SELLER && !Objects.equals(order.getSeller().getId(), actorId)) {
                throw new IllegalArgumentException("Seul le vendeur concerné peut confirmer ce paiement");
            }
            if (partyType == PaymentPartyType.ORGANISATION) {
                if (order.getOrganisation() == null) {
                    throw new IllegalArgumentException("Cette commande n'est liée à aucune organisation");
                }
                requireOrganisationAuthority(order.getOrganisation(), actorId);
            }
            if (partyType != PaymentPartyType.SELLER && partyType != PaymentPartyType.ORGANISATION) {
                throw new IllegalArgumentException("Cette partie ne peut pas confirmer depuis cet endpoint");
            }
            return order;
        }
        if (order.getStatus() != OrderStatus.AWAITING_CONFIRMATION) {
            throw new IllegalStateException("La commande n'attend pas de confirmation de paiement");
        }

        PaymentConfirmation confirmation;
        if (partyType == PaymentPartyType.SELLER) {
            if (!Objects.equals(order.getSeller().getId(), actorId)) {
                throw new IllegalArgumentException("Seul le vendeur concerné peut confirmer ce paiement");
            }
            confirmation = findOrCreateConfirmation(order, PaymentPartyType.SELLER);
        } else if (partyType == PaymentPartyType.ORGANISATION) {
            if (order.getOrganisation() == null) {
                throw new IllegalArgumentException("Cette commande n'est liée à aucune organisation");
            }
            requireOrganisationAuthority(order.getOrganisation(), actorId);
            confirmation = findOrCreateConfirmation(order, PaymentPartyType.ORGANISATION);
        } else {
            throw new IllegalArgumentException("Cette partie ne peut pas confirmer depuis cet endpoint");
        }

        confirmation.setStatus(PaymentConfirmationStatus.CONFIRMED);
        confirmation.setPartyUser(partyType == PaymentPartyType.SELLER ? order.getSeller() : null);
        confirmation.setOrganisation(partyType == PaymentPartyType.ORGANISATION ? order.getOrganisation() : null);
        confirmation.setReason(reason);
        confirmation.setActedAt(LocalDateTime.now());
        evaluatePaid(order);
        BusinessOrder savedOrder = orderRepository.save(order);
        String action = savedOrder.getStatus() == OrderStatus.PAID ? "PAYMENT_PAID" : "PAYMENT_PARTIALLY_CONFIRMED";
        publishOrderNotification(savedOrder, action, reason, true, true, true);
        return savedOrder;
    }

    @Transactional
    public BusinessOrder rejectPayment(Long orderId, Long actorId, PaymentPartyType partyType, String reason) {
        BusinessOrder order = findOrder(orderId);
        if (order.getStatus() != OrderStatus.AWAITING_CONFIRMATION) {
            throw new IllegalStateException("Le paiement ne peut pas être rejeté dans cet état");
        }

        PaymentConfirmation confirmation;
        if (partyType == PaymentPartyType.SELLER) {
            if (!Objects.equals(order.getSeller().getId(), actorId)) {
                throw new IllegalArgumentException("Seul le vendeur concerné peut rejeter ce paiement");
            }
            confirmation = findOrCreateConfirmation(order, PaymentPartyType.SELLER);
            confirmation.setPartyUser(order.getSeller());
        } else if (partyType == PaymentPartyType.ORGANISATION) {
            if (order.getOrganisation() == null) {
                throw new IllegalArgumentException("Cette commande n'est liée à aucune organisation");
            }
            requireOrganisationAuthority(order.getOrganisation(), actorId);
            confirmation = findOrCreateConfirmation(order, PaymentPartyType.ORGANISATION);
            confirmation.setOrganisation(order.getOrganisation());
        } else {
            throw new IllegalArgumentException("Cette partie ne peut pas rejeter depuis cet endpoint");
        }

        confirmation.setStatus(PaymentConfirmationStatus.REJECTED);
        confirmation.setReason(reason);
        confirmation.setActedAt(LocalDateTime.now());
        order.setStatus(OrderStatus.PAYMENT_REJECTED);
        BusinessOrder savedOrder = orderRepository.save(order);
        publishOrderNotification(savedOrder, "PAYMENT_REJECTED", reason, true, true, true);
        return savedOrder;
    }

    @Transactional
    public BusinessOrder cancelOrder(Long orderId, Long buyerId, String reason) {
        BusinessOrder order = findOrder(orderId);
        requireBuyer(order, buyerId);
        requireCancellableAndNotPaid(order);
        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelledAt(LocalDateTime.now());
        order.setCancellationReason(reason);
        BusinessOrder savedOrder = orderRepository.save(order);
        publishOrderNotification(savedOrder, "ORDER_CANCELLED", reason, true, true, true);
        return savedOrder;
    }

    @Transactional(readOnly = true)
    public List<BusinessOrder> getBuyerOrders(Long buyerId) {
        return orderRepository.findByBuyerIdOrderByCreatedAtDesc(buyerId);
    }

    @Transactional(readOnly = true)
    public List<BusinessOrder> getSellerOrders(Long sellerId) {
        return orderRepository.findBySellerIdOrderByCreatedAtDesc(sellerId);
    }

    @Transactional(readOnly = true)
    public List<BusinessOrder> getOrganisationOrders(Long organisationId, Long actorId) {
        Organisation organisation = organisationRepository.findById(organisationId)
                .orElseThrow(() -> new IllegalArgumentException("Organisation introuvable"));
        requireOrganisationAuthority(organisation, actorId);
        return orderRepository.findByOrganisationIdOrderByCreatedAtDesc(organisationId);
    }

    @Transactional(readOnly = true)
    public BusinessOrder getOrder(Long orderId, Long actorId) {
        BusinessOrder order = findOrder(orderId);
        boolean buyer = Objects.equals(order.getBuyer().getId(), actorId);
        boolean seller = Objects.equals(order.getSeller().getId(), actorId);
        boolean organisationMember = order.getOrganisation() != null
                && canAccessOrganisation(order.getOrganisation(), actorId);
        if (!buyer && !seller && !organisationMember) {
            throw new IllegalArgumentException("Vous n'avez pas accès à cette commande");
        }
        return order;
    }

    public OrderResponse toResponse(BusinessOrder order) {
        List<OrderItemResponse> items = order.getItems().stream().map(item -> OrderItemResponse.builder()
                .id(item.getId())
                .product_id(item.getProduct().getId())
                .product_name(item.getProduct().getName())
                .quantity(item.getQuantity())
                .unit_price(item.getUnitPrice())
                .total_price(item.getTotalPrice())
                .build()).toList();

        List<PaymentConfirmationResponse> confirmations = order.getPaymentConfirmations().stream().map(c ->
                PaymentConfirmationResponse.builder()
                        .party_type(c.getPartyType())
                        .party_user_id(c.getPartyUser() == null ? null : c.getPartyUser().getId())
                        .organisation_id(c.getOrganisation() == null ? null : c.getOrganisation().getId())
                        .status(c.getStatus())
                        .reason(c.getReason())
                        .acted_at(c.getActedAt())
                        .build()).collect(Collectors.toList());

        return OrderResponse.builder()
                .id(order.getId())
                .buyer_id(order.getBuyer().getId())
                .buyer_name(order.getBuyer().getFullName())
                .seller_id(order.getSeller().getId())
                .seller_name(order.getSeller().getFullName())
                .organisation_id(order.getOrganisation() == null ? null : order.getOrganisation().getId())
                .organisation_name(order.getOrganisation() == null ? null : order.getOrganisation().getName())
                .need_id(order.getNeed() == null ? null : order.getNeed().getId())
                .auction_id(order.getAuction() == null ? null : order.getAuction().getId())
                .items(items)
                .payment_confirmations(confirmations)
                .total_amount(order.getTotalAmount())
                .currency(order.getCurrency())
                .status(order.getStatus())
                .created_at(order.getCreatedAt())
                .updated_at(order.getUpdatedAt())
                .paid_at(order.getPaidAt())
                .cancelled_at(order.getCancelledAt())
                .cancellation_reason(order.getCancellationReason())
                .build();
    }

    private BusinessOrder findOrder(Long orderId) {
        return orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalArgumentException("Commande introuvable"));
    }

    private void requireBuyer(BusinessOrder order, Long buyerId) {
        if (!Objects.equals(order.getBuyer().getId(), buyerId)) {
            throw new IllegalArgumentException("Seul l'acheteur concerné peut effectuer cette action");
        }
    }

    private void requireCancellableAndNotPaid(BusinessOrder order) {
        if (order.getStatus() == OrderStatus.PAID || order.getStatus() == OrderStatus.CANCELLED) {
            throw new IllegalStateException("Cette commande ne peut plus être annulée ou remise en paiement");
        }
    }

    private void ensureBuyerConfirmation(BusinessOrder order, Long buyerId, PaymentConfirmationStatus status) {
        PaymentConfirmation confirmation = findOrCreateConfirmation(order, PaymentPartyType.BUYER);
        confirmation.setPartyUser(userRepository.findById(buyerId).orElse(order.getBuyer()));
        confirmation.setStatus(status);
        confirmation.setActedAt(LocalDateTime.now());
    }

    private void ensureSellerConfirmation(BusinessOrder order, Long sellerId) {
        PaymentConfirmation confirmation = findOrCreateConfirmation(order, PaymentPartyType.SELLER);
        confirmation.setPartyUser(userRepository.findById(sellerId).orElse(order.getSeller()));
        confirmation.setStatus(PaymentConfirmationStatus.PENDING);
    }

    private void ensureOrganisationConfirmation(BusinessOrder order, Long organisationId) {
        PaymentConfirmation confirmation = findOrCreateConfirmation(order, PaymentPartyType.ORGANISATION);
        confirmation.setOrganisation(order.getOrganisation());
        confirmation.setStatus(PaymentConfirmationStatus.PENDING);
    }

    private PaymentConfirmation findOrCreateConfirmation(BusinessOrder order, PaymentPartyType partyType) {
        return order.getPaymentConfirmations().stream()
                .filter(c -> c.getPartyType() == partyType)
                .findFirst()
                .orElseGet(() -> {
                    PaymentConfirmation confirmation = PaymentConfirmation.builder()
                            .partyType(partyType)
                            .status(PaymentConfirmationStatus.PENDING)
                            .build();
                    order.addConfirmation(confirmation);
                    return confirmation;
                });
    }

    private void evaluatePaid(BusinessOrder order) {
        boolean allConfirmed = order.getPaymentConfirmations().stream()
                .filter(c -> c.getPartyType() == PaymentPartyType.BUYER
                        || c.getPartyType() == PaymentPartyType.SELLER
                        || (order.getOrganisation() != null && c.getPartyType() == PaymentPartyType.ORGANISATION))
                .allMatch(c -> c.getStatus() == PaymentConfirmationStatus.CONFIRMED);

        if (allConfirmed && order.getStatus() != OrderStatus.PAID) {
            order.setStatus(OrderStatus.PAID);
            order.setPaidAt(LocalDateTime.now(java.time.ZoneOffset.UTC));
            billingService.applyPlatformCommissionWhenPaid(order);
        }
    }

    private boolean canAccessOrganisation(Organisation organisation, Long actorId) {
        if (organisation.getOwner() != null && Objects.equals(organisation.getOwner().getId(), actorId)) {
            return true;
        }
        return organisationMemberRepository.findByOrganisationIdAndUserIdAndStatus(
                        organisation.getId(), actorId, MemberStatus.ACTIVE)
                .isPresent();
    }

    private void requireOrganisationAuthority(Organisation organisation, Long actorId) {
        if (!canAccessOrganisation(organisation, actorId)) {
            throw new IllegalArgumentException("Vous n'êtes pas autorisé à agir pour cette organisation");
        }
    }

    private void publishOrderNotification(BusinessOrder order, String action, String reason,
                                          boolean includeBuyer, boolean includeSeller,
                                          boolean includeOrganisation) {
        List<OrderNotificationEvent.OrderNotificationRecipient> recipients = new ArrayList<>();

        if (includeBuyer && order.getBuyer() != null) {
            recipients.add(new OrderNotificationEvent.OrderNotificationRecipient(
                    "BUYER",
                    order.getBuyer().getFullName(),
                    order.getBuyer().getEmail(),
                    order.getBuyer().getPhoneNumber(),
                    order.getBuyer().getLanguage()
            ));
        }

        if (includeSeller && order.getSeller() != null) {
            recipients.add(new OrderNotificationEvent.OrderNotificationRecipient(
                    "SELLER",
                    order.getSeller().getFullName(),
                    order.getSeller().getEmail(),
                    order.getSeller().getPhoneNumber(),
                    order.getSeller().getLanguage()
            ));
        }

        if (includeOrganisation && order.getOrganisation() != null) {
            recipients.add(new OrderNotificationEvent.OrderNotificationRecipient(
                    "ORGANISATION",
                    order.getOrganisation().getName(),
                    null,
                    order.getOrganisation().getPhoneNumber(),
                    order.getOrganisation().getOwner() != null ? order.getOrganisation().getOwner().getLanguage() : "fr"
            ));
        }

        eventPublisher.publishEvent(new OrderNotificationEvent(
                this,
                order.getId(),
                action,
                reason,
                order.getStatus(),
                order.getTotalAmount(),
                order.getCurrency(),
                recipients
        ));
    }
}
