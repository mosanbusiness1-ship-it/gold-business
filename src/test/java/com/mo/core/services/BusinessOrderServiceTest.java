package com.mo.core.services;

import com.mo.auth.User;
import com.mo.core.model.orders.BusinessOrder;
import com.mo.core.model.organisations.Organisation;
import com.mo.core.repositories.jpa.*;
import com.mo.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static com.mo.core.enums.OrderStatus.*;
import static com.mo.core.enums.PaymentPartyType.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BusinessOrderServiceTest {
    private BusinessOrderRepository orderRepository;
    private OrganisationMemberRepository memberRepository;
    private OrganisationBillingService billingService;
    private BusinessOrderService service;
    private ApplicationEventPublisher eventPublisher;

    @BeforeEach
    void setUp() {
        orderRepository = mock(BusinessOrderRepository.class);
        memberRepository = mock(OrganisationMemberRepository.class);
        billingService = mock(OrganisationBillingService.class);
        eventPublisher = mock(ApplicationEventPublisher.class);
        service = new BusinessOrderService(
                orderRepository,
                mock(ProductRepository.class),
                mock(UserRepository.class),
                mock(OrganisationRepository.class),
                mock(UserNeedRepository.class),
                mock(AuctionRepository.class),
                memberRepository,
                billingService,
                eventPublisher
        );
    }

    @Test
    void sellerAndOrganisationConfirmationShouldMarkOrderPaid() {
        User buyer = user(1L);
        User seller = user(2L);
        Organisation organisation = new Organisation();
        organisation.setId(3L);
        organisation.setOwner(seller);

        BusinessOrder order = BusinessOrder.builder()
                .id(10L)
                .buyer(buyer)
                .seller(seller)
                .organisation(organisation)
                .status(AWAITING_CONFIRMATION)
                .build();

        when(orderRepository.findById(10L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(BusinessOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BusinessOrder initiated = service.markPaymentReceived(10L, 1L);
        assertEquals(AWAITING_CONFIRMATION, initiated.getStatus());

        BusinessOrder sellerConfirmed = service.confirmPayment(10L, 2L, SELLER, null);
        assertEquals(AWAITING_CONFIRMATION, sellerConfirmed.getStatus());

        when(memberRepository.findByOrganisationIdAndUserIdAndStatus(anyLong(), anyLong(), any()))
                .thenReturn(Optional.empty());
        organisation.setOwner(user(4L));

        IllegalArgumentException denied = assertThrows(IllegalArgumentException.class,
                () -> service.confirmPayment(10L, 2L, ORGANISATION, null));
        assertTrue(denied.getMessage().contains("autorisé"));

        organisation.setOwner(seller);
        BusinessOrder organisationConfirmed = service.confirmPayment(10L, 2L, ORGANISATION, null);
        assertEquals(PAID, organisationConfirmed.getStatus());
        assertNotNull(organisationConfirmed.getPaidAt());

        BusinessOrder repeatedConfirmation = service.confirmPayment(10L, 2L, ORGANISATION, "confirmation répétée");
        assertSame(organisationConfirmed, repeatedConfirmation);
        verify(billingService, times(1)).applyPlatformCommissionWhenPaid(organisationConfirmed);
    }

    @Test
    void buyerCanCancelOnlyBeforePaid() {
        User buyer = user(1L);
        User seller = user(2L);
        BusinessOrder order = BusinessOrder.builder()
                .id(11L).buyer(buyer).seller(seller).status(CREATED).build();

        when(orderRepository.findById(11L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(BusinessOrder.class))).thenAnswer(invocation -> invocation.getArgument(0));

        BusinessOrder cancelled = service.cancelOrder(11L, 1L, "Plus besoin");

        assertEquals(CANCELLED, cancelled.getStatus());
        assertEquals("Plus besoin", cancelled.getCancellationReason());
    }

    private User user(Long id) {
        User user = new User();
        user.setId(id);
        user.setFullName("Utilisateur " + id);
        return user;
    }
}
