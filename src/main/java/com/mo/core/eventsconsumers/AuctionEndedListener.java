package com.mo.core.eventsconsumers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mo.core.dtos.NotificationData;
import com.mo.core.dtos.autoPurchase.AutoPurchaseDTO;
import com.mo.core.events.AuctionEndedEvent;
import com.mo.core.model.auctions.Auction;
import com.mo.core.model.products.AbstractProduct;
import com.mo.core.model.organisations.Organisation;
import com.mo.core.repositories.jpa.OrganisationRepository;
import com.mo.notification.events.NotificationEvent;
import com.mo.core.services.AuctionService;
import com.mo.core.services.BidService;
import com.mo.core.services.audit.AuditLogService;
import com.mo.core.visitors.product_visitors.ProductVisitor;
import com.mo.core.kafka.producers.MessageProducer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.ApplicationEventPublisherAware;

/**
 * Listener critique pour la fin des enchères
 * Responsable de:
 * - Calcul du produit gagnant
 * - Mise à jour du statut des bids
 * - Notification de l'utilisateur
 * - Audit trail complet avec persistence
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class AuctionEndedListener implements ApplicationEventPublisherAware {

    private final ProductVisitor<Double> qualityEvaluationVisitor;
    private final AuctionService auctionService;
    private final BidService bidService;
    private final ObjectMapper objectMapper;
    private final AuditLogService auditLogService;
    private final OrganisationRepository organisationRepository;
    private final MessageProducer messageProducer;
    private ApplicationEventPublisher eventPublisher;

    @EventListener
    public void handleAuctionEnded(AuctionEndedEvent event) {
        Auction auction = event.getAuction();
        Long auctionId = auction.getId();
        Long userId = auction.getNeed() != null && auction.getNeed().getUser() != null
            ? auction.getNeed().getUser().getId() : null;

        log.info("[AUCTION_ENDED] Handling ended auction id={}", auctionId);

        try {
            // 1. Enregistrement d'audit initial
            var auditLog = auditLogService.logEventSuccess(
                    "AUCTION_ENDED",
                    String.format("Auction %d processing started", auctionId),
                    event,
                    userId
            );
            Long auditLogId = auditLog.getId();

            List<AbstractProduct> products = auctionService.getProducts(auctionId);
            BigDecimal maxPrice = auction.getNeed() != null ? auction.getNeed().getMaxPrice() : null;
            if (maxPrice == null || maxPrice.compareTo(BigDecimal.ZERO) <= 0) {
                log.warn("[AUCTION_ENDED] Auction {} has no valid buyer budget", auctionId);
                auction.setActived(false);
                auctionService.save(auction);
                auditLogService.markAsPublished(auditLogId, "auction-ended-invalid-budget");
                return;
            }
            double alpha = 0.5; // pondération qualité/prix

            // 2. Calcul du produit gagnant
            AbstractProduct winningProduct = products.stream()
                    .filter(product -> product.isEnabled())
                    .filter(product -> product.getQuantity() >= auction.getNeed().getQuantity())
                    .filter(product -> product.getPrice() != null && product.getPrice().compareTo(maxPrice) <= 0)
                    .filter(product -> auction.getNeed().getCurrency() == null
                            || product.getCurrency() == auction.getNeed().getCurrency())
                    .max(Comparator.comparingDouble(p -> {
                        double quality = p.accept(qualityEvaluationVisitor);
                        double priceScore = 1 - (p.getPrice().doubleValue() / maxPrice.doubleValue());
                        return alpha * priceScore + (1 - alpha) * quality;
                    }))
                    .orElse(null);

            if (winningProduct != null) {
                log.info("[AUCTION_ENDED] ✅ Winning product for auction {}: {} (price: {}, quality leverage)", 
                        auctionId, winningProduct.getName(), winningProduct.getPrice());

                // 3. Marquer les bids comme gagnants/perdants
                try {
                    bidService.markBidStatus(auctionId, winningProduct.getId());
                    log.debug("[AUCTION_ENDED] Bid status updated for auction {} with winning product {}", 
                            auctionId, winningProduct.getId());
                } catch (Exception e) {
                    log.error("[AUCTION_ENDED] ❌ Failed to update bid status for auction {}", auctionId, e);
                    auditLogService.markAsKafkaFailed(auditLogId, "auction-ended-process", 
                            "Bid status update failed: " + e.getMessage());
                }

                // 4. Publier notifications Spring
                try {
                    NotificationData buyerNotification = prepareNotification(auction, winningProduct);
                    eventPublisher.publishEvent(new NotificationEvent(this, buyerNotification));

                    if (winningProduct.getOwner() != null) {
                        NotificationData sellerNotification = copyForRecipient(
                                buyerNotification,
                                winningProduct.getOwner().getFullName(),
                                winningProduct.getOwner().getEmail(),
                                winningProduct.getOwner().getPhoneNumber(),
                                winningProduct.getOwner().getLanguage()
                        );
                        sellerNotification.setEventType("auction_won_seller");
                        eventPublisher.publishEvent(new NotificationEvent(this, sellerNotification));
                    }

                    log.info("[AUCTION_ENDED] Published winning auction notifications for auction {}", auctionId);
                } catch (Exception e) {
                    log.error("[AUCTION_ENDED] ❌ Failed to publish auction winning notification", e);
                    auditLogService.markAsKafkaFailed(auditLogId, "notify-user-for-winningAuction", 
                            "Notification publish failed: " + e.getMessage());
                }

                // 5. Notifier les organisations liées au produit gagnant
                try {
                    notifyOrganisations(auction, winningProduct, prepareNotification(auction, winningProduct));
                } catch (Exception e) {
                    log.error("[AUCTION_ENDED] ❌ Failed to notify organisations for auction {}", auctionId, e);
                    auditLogService.markAsKafkaFailed(auditLogId, "notify-organisations", 
                            "Organisation notification failed: " + e.getMessage());
                }

                if (auction.getNeed().isAutoPurchase()) {
                    publishAutoPurchase(auction, winningProduct);
                }
            } else {
                log.warn("[AUCTION_ENDED] ⚠️ No winning product found for auction {}", auctionId);
                auditLogService.markAsKafkaFailed(auditLogId, "auction-ended-process", "No winning product found");
            }

            // 5. Marquer l'enchère comme terminée et persister
            try {
                auction.setActived(false);
                auctionService.save(auction);
                auditLogService.markAsPublished(auditLogId, "auction-ended-process");
                log.info("[AUCTION_ENDED] ✅ Auction {} completed successfully and saved", auctionId);
            } catch (Exception e) {
                log.error("[AUCTION_ENDED] ❌ Failed to persist auction {} status", auctionId, e);
                auditLogService.markAsKafkaFailed(auditLogId, "auction-persistence", 
                        "Failed to persist auction: " + e.getMessage());
            }

        } catch (Exception e) {
            log.error("[AUCTION_ENDED] ❌ CRITICAL ERROR in auction processing for auctionId={}", auctionId, e);
            try {
                auditLogService.logEventFailure(
                        "AUCTION_ENDED",
                        String.format("Critical error processing auction %d", auctionId),
                        event,
                        userId,
                        e
                );
            } catch (Exception auditError) {
                log.error("[AUCTION_ENDED] ❌ Failed to log critical error to audit", auditError);
            }
        }
    }

    /**
     * Préparer les données de notification pour l'utilisateur
     */
    private NotificationData prepareNotification(Auction auction, AbstractProduct winningProduct) {
        NotificationData notification = new NotificationData();
        
        if (auction.getNeed() != null && auction.getNeed().getUser() != null) {
            var u = auction.getNeed().getUser();
            notification.setUserName(u.getUsername());
            notification.setUserFullName(u.getFullName());
            notification.setUserPhoneNumber(u.getPhoneNumber());
            notification.setUserEmail(u.getEmail());
            notification.setUserLanguage(u.getLanguage());
        }

        notification.setProductAmount(winningProduct.getPrice());
        notification.setProductCurrency(winningProduct.getCurrency());
        notification.setProductName(winningProduct.getName());
        notification.setProductQuantity(auction.getNeed() != null ? auction.getNeed().getQuantity() : 1);
        notification.setNeedDescription(auction.getNeed() != null ? auction.getNeed().getDescription() : null);
        notification.setEventType("auction_won");
        notification.setMatchType("auction_win");
        notification.setAuctionId(auction.getId());
        notification.setNeedId(auction.getNeed() != null ? auction.getNeed().getId() : null);
        notification.setProductId(winningProduct.getId());
        notification.setEventTimestamp(LocalDateTime.now().toString());

        return notification;
    }

    /**
     * Notifier les organisations liées au produit gagnant
     */
    private void notifyOrganisations(Auction auction, AbstractProduct winningProduct, NotificationData buyerNotification) {
        for (Organisation org : organisationRepository.findByProductId(winningProduct.getId())) {
                try {
                    String ownerName = org.getOwner() != null ? org.getOwner().getFullName() : org.getName();
                    String ownerEmail = org.getOwner() != null ? org.getOwner().getEmail() : null;
                    String ownerPhone = org.getPhoneNumber() != null ? org.getPhoneNumber()
                            : org.getOwner() != null ? org.getOwner().getPhoneNumber() : null;
                    String ownerLanguage = org.getOwner() != null ? org.getOwner().getLanguage() : "fr";
                    NotificationData notification = copyForRecipient(buyerNotification, ownerName, ownerEmail, ownerPhone, ownerLanguage);
                    notification.setEventType("auction_won_organisation");
                    eventPublisher.publishEvent(new NotificationEvent(this, notification));
                    log.info("[AUCTION_ENDED] Notified organisation {} for auction {}", org.getId(), auction.getId());
                } catch (Exception e) {
                    log.error("[AUCTION_ENDED] ❌ Failed to notify organisation {} for auction {}", org.getId(), auction.getId(), e);
                }
        }
    }

    private void publishAutoPurchase(Auction auction, AbstractProduct winningProduct) {
        var buyer = auction.getNeed().getUser();
        var seller = winningProduct.getOwner();
        if (buyer == null || seller == null
                || buyer.getExternalWalletId() == null || buyer.getExternalWalletId().isBlank()
                || seller.getExternalWalletId() == null || seller.getExternalWalletId().isBlank()) {
            log.warn("[AUCTION_ENDED] Auto-purchase skipped for auction {}: buyer/seller wallet is missing", auction.getId());
            return;
        }

        AutoPurchaseDTO request = new AutoPurchaseDTO(
                buyer.getExternalWalletId(),
                seller.getExternalWalletId(),
                winningProduct.getId(),
                winningProduct.getName(),
                auction.getNeed().getQuantity(),
                winningProduct.getCurrency(),
                winningProduct.getPrice().multiply(BigDecimal.valueOf(auction.getNeed().getQuantity()))
        );

        try {
            messageProducer.send("auto-purchase", objectMapper.writeValueAsString(request))
                    .thenAccept(result -> log.info("[AUCTION_ENDED] Auto-purchase request sent for auction {}", auction.getId()))
                    .exceptionally(error -> {
                        log.error("[AUCTION_ENDED] Kafka auto-purchase request failed for auction {}", auction.getId(), error);
                        return null;
                    });
        } catch (Exception error) {
            log.error("[AUCTION_ENDED] Could not serialize auto-purchase request for auction {}", auction.getId(), error);
        }
    }

    private NotificationData copyForRecipient(NotificationData source, String name, String email,
                                               String phoneNumber, String language) {
        NotificationData copy = new NotificationData();
        copy.setUserName(name);
        copy.setUserFullName(name);
        copy.setUserEmail(email);
        copy.setUserPhoneNumber(phoneNumber);
        copy.setUserLanguage(language);
        copy.setProductAmount(source.getProductAmount());
        copy.setProductCurrency(source.getProductCurrency());
        copy.setProductName(source.getProductName());
        copy.setProductQuantity(source.getProductQuantity());
        copy.setNeedDescription(source.getNeedDescription());
        copy.setEventType(source.getEventType());
        copy.setMatchType(source.getMatchType());
        copy.setAuctionId(source.getAuctionId());
        copy.setNeedId(source.getNeedId());
        copy.setProductId(source.getProductId());
        copy.setEventTimestamp(source.getEventTimestamp());
        return copy;
    }

    @Override
    public void setApplicationEventPublisher(ApplicationEventPublisher applicationEventPublisher) {
        this.eventPublisher = applicationEventPublisher;
    }
}

