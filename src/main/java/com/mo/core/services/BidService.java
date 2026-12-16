package com.mo.core.services;

import com.mo.auth.User;
import com.mo.core.model.auctions.Auction;
import com.mo.core.model.auctions.Bid;
import com.mo.core.repositories.jpa.AuctionRepository;
import com.mo.core.repositories.jpa.BidRepository;
import com.mo.core.repositories.jpa.ProductRepository;
import com.mo.repositories.UserRepository;
import com.mo.core.model.products.AbstractProduct;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

import com.mo.core.events.AuctionBidEvent;
import com.mo.core.enums.OrganisationVisibility;
import com.mo.core.model.organisations.Organisation;
import com.mo.core.repositories.jpa.OrganisationRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.context.ApplicationEventPublisher;

@Service
public class BidService {

    private final BidRepository bidRepository;
    private final AuctionRepository auctionRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final OrganisationMembershipService organisationMembershipService;
    private final OrganisationRepository organisationRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Autowired
    public BidService(BidRepository bidRepository,
                      AuctionRepository auctionRepository,
                      ProductRepository productRepository,
                      UserRepository userRepository,
                      OrganisationMembershipService organisationMembershipService,
                      OrganisationRepository organisationRepository,
                      ApplicationEventPublisher eventPublisher) {
        this.bidRepository = bidRepository;
        this.auctionRepository = auctionRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.organisationMembershipService = organisationMembershipService;
        this.organisationRepository = organisationRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public Bid placeBid(Long auctionId, Long productId, Long bidderId, Long organisationId, BigDecimal amount) {
        Auction auction = auctionRepository.findByIdWithProducts(auctionId)
                .orElseThrow(() -> new IllegalArgumentException("Auction introuvable: " + auctionId));

        if (!auction.isOpen()) {
            throw new IllegalStateException("Cette enchère est fermée ou inactive.");
        }

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Le montant de l'enchère doit être positif.");
        }

        if (auction.getNeed() == null || auction.getNeed().getMaxPrice() == null
                || auction.getNeed().getMaxPrice().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Cette enchère ne définit pas de montant maximum valide.");
        }

        if (amount.compareTo(auction.getNeed().getMaxPrice()) > 0) {
            throw new IllegalArgumentException("Le montant de l'offre ne doit pas dépasser le montant maximum défini sur l'enchère.");
        }

        User bidder = userRepository.findById(bidderId)
                .orElseThrow(() -> new IllegalArgumentException("Utilisateur introuvable: " + bidderId));

        enforceBidVisibilityRules(auction, bidder.getId());

        Organisation organisation = null;
        if (organisationId != null) {
            organisation = organisationRepository.findById(organisationId)
                    .orElseThrow(() -> new IllegalArgumentException("Organisation introuvable: " + organisationId));

            if (auction.getNeed() == null || auction.getNeed().getOrganisations() == null ||
                auction.getNeed().getOrganisations().stream().noneMatch(org -> org.getId().equals(organisationId))) {
                throw new IllegalArgumentException("L'organisation ne participe pas à cette enchère");
            }
        }

        AbstractProduct product = productRepository.findById(productId)
                .orElseThrow(() -> new IllegalArgumentException("Produit introuvable: " + productId));

        Bid bid = new Bid();
        bid.setAuction(auction);
        bid.setProduct(product);
        bid.setBidder(bidder);
        bid.setOrganisation(organisation);
        bid.setAmount(amount);

        auction.getProducts().add(product);
        auctionRepository.save(auction);

        Bid savedBid = bidRepository.save(bid);

        AuctionBidEvent event = new AuctionBidEvent();
        event.setAuctionId(auctionId);
        event.setBidId(savedBid.getId());
        event.setBidderId(bidderId);
        event.setProductId(productId);
        event.setAmount(amount);
        event.setEventType("auction_bid_updated");
        event.setOccurredAt(java.time.LocalDateTime.now());
        eventPublisher.publishEvent(event);

        // TODO: Publish to Kafka or other messaging system if needed

        return savedBid;
    }

    private void enforceBidVisibilityRules(Auction auction, Long bidderId) {
        if (auction == null || auction.getNeed() == null || auction.getNeed().getOrganisations() == null || auction.getNeed().getOrganisations().isEmpty()) {
            return;
        }

        boolean hasRestrictedOrg = auction.getNeed().getOrganisations().stream()
                .filter(org -> org != null)
                .anyMatch(org -> org.getVisibility() == OrganisationVisibility.PROTECTED || org.getVisibility() == OrganisationVisibility.PRIVATE);

        if (!hasRestrictedOrg) {
            return;
        }

        boolean isMemberOfAnyRestrictedOrg = auction.getNeed().getOrganisations().stream()
                .filter(org -> org != null)
                .filter(org -> org.getVisibility() == OrganisationVisibility.PROTECTED || org.getVisibility() == OrganisationVisibility.PRIVATE)
                .anyMatch(org -> organisationMembershipService.isMember(bidderId, org.getId()));

        if (!isMemberOfAnyRestrictedOrg) {
            throw new AccessDeniedException("This auction is restricted to organisation members only.");
        }
    }

    public List<Bid> getBidsForAuction(Long auctionId) {
        return bidRepository.findByAuctionId(auctionId);
    }

    @Transactional
    public Bid updateBidAmount(Long auctionId, Long bidId, Long sellerId, BigDecimal amount) {
        Bid bid = bidRepository.findById(bidId)
                .orElseThrow(() -> new IllegalArgumentException("Bid introuvable: " + bidId));

        if (bid.getAuction() == null || !auctionId.equals(bid.getAuction().getId())) {
            throw new IllegalArgumentException("Ce bid n'appartient pas à cette enchère.");
        }

        if (bid.getBidder() == null || !sellerId.equals(bid.getBidder().getId())) {
            throw new AccessDeniedException("Vous n'êtes pas autorisé à modifier ce bid.");
        }

        if (!bid.getAuction().isOpen()) {
            throw new IllegalStateException("Cette enchère est fermée ou inactive.");
        }

        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Le montant du bid doit être positif.");
        }

        if (amount.compareTo(bid.getAmount()) >= 0) {
            throw new IllegalArgumentException("Le nouveau montant doit être strictement inférieur au montant actuel.");
        }

        bid.setAmount(amount);
        return bidRepository.save(bid);
    }

    @Transactional
    public void markBidStatus(Long auctionId, Long winningProductId) {
        List<Bid> bids = bidRepository.findByAuctionId(auctionId);
        for (Bid bid : bids) {
            if (bid.getProduct().getId().equals(winningProductId)) {
                bid.setStatus(com.mo.core.model.auctions.BidStatus.WON);
            } else {
                bid.setStatus(com.mo.core.model.auctions.BidStatus.LOST);
            }
            bidRepository.save(bid);
        }
    }
}
