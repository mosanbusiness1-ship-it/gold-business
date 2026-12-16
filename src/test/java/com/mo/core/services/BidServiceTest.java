package com.mo.core.services;

import com.mo.auth.User;
import com.mo.core.model.auctions.Auction;
import com.mo.core.model.auctions.Bid;
import com.mo.core.model.needs.AbstractUserNeed;
import com.mo.core.model.products.AbstractProduct;
import com.mo.core.repositories.jpa.AuctionRepository;
import com.mo.core.repositories.jpa.BidRepository;
import com.mo.core.repositories.jpa.OrganisationRepository;
import com.mo.core.repositories.jpa.ProductRepository;
import com.mo.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BidServiceTest {

    private AuctionRepository auctionRepository;
    private BidRepository bidRepository;
    private ProductRepository productRepository;
    private UserRepository userRepository;
    private BidService bidService;

    @BeforeEach
    void setUp() {
        auctionRepository = mock(AuctionRepository.class);
        bidRepository = mock(BidRepository.class);
        productRepository = mock(ProductRepository.class);
        userRepository = mock(UserRepository.class);
        bidService = new BidService(
                bidRepository,
                auctionRepository,
                productRepository,
                userRepository,
                mock(OrganisationMembershipService.class),
                mock(OrganisationRepository.class),
                mock(ApplicationEventPublisher.class)
        );
    }

    @Test
    void shouldAcceptAmountEqualToAuctionMaximum() {
        Auction auction = openAuction(BigDecimal.valueOf(20_000));
        User bidder = new User();
        bidder.setId(10L);
        AbstractProduct product = mock(AbstractProduct.class);
        when(product.getId()).thenReturn(17L);

        when(auctionRepository.findByIdWithProducts(25L)).thenReturn(Optional.of(auction));
        when(userRepository.findById(10L)).thenReturn(Optional.of(bidder));
        when(productRepository.findById(17L)).thenReturn(Optional.of(product));
        when(bidRepository.save(any(Bid.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Bid bid = bidService.placeBid(25L, 17L, 10L, null, BigDecimal.valueOf(20_000));

        assertEquals(BigDecimal.valueOf(20_000), bid.getAmount());
        verify(bidRepository).save(any(Bid.class));
    }

    @Test
    void shouldRejectAmountAboveAuctionMaximum() {
        Auction auction = openAuction(BigDecimal.valueOf(20_000));

        when(auctionRepository.findByIdWithProducts(25L)).thenReturn(Optional.of(auction));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> bidService.placeBid(25L, 17L, 10L, null, BigDecimal.valueOf(20_001)));

        assertEquals("Le montant de l'offre ne doit pas dépasser le montant maximum défini sur l'enchère.",
                exception.getMessage());
    }

    @Test
    void shouldAllowSellerToLowerOwnedBidOnOpenAuction() {
        User seller = new User();
        seller.setId(10L);
        Bid existingBid = existingBid(25L, seller, BigDecimal.valueOf(15_000));
        when(bidRepository.findById(41L)).thenReturn(Optional.of(existingBid));
        when(bidRepository.save(existingBid)).thenReturn(existingBid);

        Bid updatedBid = bidService.updateBidAmount(25L, 41L, 10L, BigDecimal.valueOf(12_500));

        assertEquals(BigDecimal.valueOf(12_500), updatedBid.getAmount());
        verify(bidRepository).save(existingBid);
    }

    @Test
    void shouldRejectUpdatingBidOwnedByAnotherSeller() {
        User seller = new User();
        seller.setId(10L);
        Bid existingBid = existingBid(25L, seller, BigDecimal.valueOf(15_000));
        when(bidRepository.findById(41L)).thenReturn(Optional.of(existingBid));

        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                () -> bidService.updateBidAmount(25L, 41L, 11L, BigDecimal.valueOf(12_500)));

        verify(bidRepository, never()).save(any(Bid.class));
    }

    @Test
    void shouldRejectAmountThatIsNotStrictlyLower() {
        User seller = new User();
        seller.setId(10L);
        Bid existingBid = existingBid(25L, seller, BigDecimal.valueOf(15_000));
        when(bidRepository.findById(41L)).thenReturn(Optional.of(existingBid));

        assertThrows(IllegalArgumentException.class,
                () -> bidService.updateBidAmount(25L, 41L, 10L, BigDecimal.valueOf(15_000)));
        assertThrows(IllegalArgumentException.class,
                () -> bidService.updateBidAmount(25L, 41L, 10L, BigDecimal.valueOf(16_000)));

        verify(bidRepository, never()).save(any(Bid.class));
    }

    @Test
    void shouldRejectUpdatingBidForAnotherAuction() {
        User seller = new User();
        seller.setId(10L);
        Bid existingBid = existingBid(25L, seller, BigDecimal.valueOf(15_000));
        when(bidRepository.findById(41L)).thenReturn(Optional.of(existingBid));

        assertThrows(IllegalArgumentException.class,
                () -> bidService.updateBidAmount(26L, 41L, 10L, BigDecimal.valueOf(12_500)));

        verify(bidRepository, never()).save(any(Bid.class));
    }

    @Test
    void shouldRejectUpdatingBidOnClosedAuction() {
        User seller = new User();
        seller.setId(10L);
        Bid existingBid = existingBid(25L, seller, BigDecimal.valueOf(15_000));
        existingBid.getAuction().setActived(false);
        when(bidRepository.findById(41L)).thenReturn(Optional.of(existingBid));

        assertThrows(IllegalStateException.class,
                () -> bidService.updateBidAmount(25L, 41L, 10L, BigDecimal.valueOf(12_500)));

        verify(bidRepository, never()).save(any(Bid.class));
    }

    private Bid existingBid(Long auctionId, User seller, BigDecimal amount) {
        Auction auction = openAuction(BigDecimal.valueOf(20_000));
        auction.setId(auctionId);
        Bid bid = new Bid();
        bid.setId(41L);
        bid.setAuction(auction);
        bid.setBidder(seller);
        bid.setAmount(amount);
        return bid;
    }

    private Auction openAuction(BigDecimal maxPrice) {
        AbstractUserNeed need = mock(AbstractUserNeed.class);
        when(need.getMaxPrice()).thenReturn(maxPrice);

        Auction auction = new Auction();
        auction.setId(25L);
        auction.setNeed(need);
        auction.setActived(true);
        return auction;
    }
}
