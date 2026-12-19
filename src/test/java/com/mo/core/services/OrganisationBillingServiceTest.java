package com.mo.core.services;

import com.mo.core.enums.BillingFrequency;
import com.mo.core.enums.Currency;
import com.mo.core.model.orders.BusinessOrder;
import com.mo.core.model.organisations.Organisation;
import com.mo.core.model.organisations.OrganisationBillingConfiguration;
import com.mo.core.repositories.jpa.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class OrganisationBillingServiceTest {
    private OrganisationBillingConfigurationRepository configurationRepository;
    private OrganisationBillingInvoiceRepository invoiceRepository;
    private BusinessOrderRepository orderRepository;
    private OrganisationBillingService service;

    @BeforeEach
    void setUp() {
        configurationRepository = mock(OrganisationBillingConfigurationRepository.class);
        invoiceRepository = mock(OrganisationBillingInvoiceRepository.class);
        orderRepository = mock(BusinessOrderRepository.class);
        service = new OrganisationBillingService(
                configurationRepository,
                invoiceRepository,
                orderRepository,
                mock(OrganisationRepository.class));
        when(invoiceRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void snapshotsPlatformCommissionAndCreatesPerTransactionInvoiceOnce() {
        Organisation organisation = new Organisation();
        organisation.setId(7L);
        organisation.setName("Organisation test");
        OrganisationBillingConfiguration configuration = OrganisationBillingConfiguration.builder()
                .organisation(organisation)
                .commissionPercent(new BigDecimal("10.00"))
                .billingFrequency(BillingFrequency.PER_TRANSACTION)
                .effectiveAt(LocalDateTime.now().minusDays(1))
                .build();
        when(configurationRepository.findFirstByOrganisationIdAndEffectiveAtLessThanEqualOrderByEffectiveAtDesc(
                eq(7L), any())).thenReturn(Optional.of(configuration));
        BusinessOrder order = BusinessOrder.builder()
                .id(20L)
                .organisation(organisation)
                .totalAmount(new BigDecimal("10.05"))
                .currency(Currency.USD)
                .paidAt(LocalDateTime.now(java.time.ZoneOffset.UTC))
                .build();

        service.applyPlatformCommissionWhenPaid(order);
        service.applyPlatformCommissionWhenPaid(order);

        assertEquals(new BigDecimal("10.00"), order.getPlatformCommissionPercent());
        assertEquals(new BigDecimal("1.01"), order.getPlatformCommissionAmount());
        assertSame(configuration, order.getPlatformBillingConfiguration());
        assertEquals(BillingFrequency.PER_TRANSACTION, order.getPlatformBillingFrequency());
        verify(configurationRepository, times(1))
                .findFirstByOrganisationIdAndEffectiveAtLessThanEqualOrderByEffectiveAtDesc(eq(7L), any());
        verify(invoiceRepository, times(2)).save(any());
    }

    @Test
    void leavesOrderWithoutOrganisationUnbilled() {
        BusinessOrder order = BusinessOrder.builder()
                .id(21L)
                .totalAmount(new BigDecimal("100.00"))
                .currency(Currency.XAF)
                .build();

        service.applyPlatformCommissionWhenPaid(order);

        assertNull(order.getPlatformCommissionAmount());
        verifyNoInteractions(configurationRepository, invoiceRepository);
    }
}
