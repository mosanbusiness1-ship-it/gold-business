package com.mo.core.services;

import com.mo.core.dtos.billing.*;
import com.mo.core.enums.BillingFrequency;
import com.mo.core.enums.BillingInvoiceStatus;
import com.mo.core.enums.OrderStatus;
import com.mo.core.model.orders.BusinessOrder;
import com.mo.core.model.organisations.Organisation;
import com.mo.core.model.organisations.OrganisationBillingConfiguration;
import com.mo.core.model.organisations.OrganisationBillingInvoice;
import com.mo.core.model.organisations.OrganisationBillingInvoiceLine;
import com.mo.core.repositories.jpa.BusinessOrderRepository;
import com.mo.core.repositories.jpa.OrganisationBillingConfigurationRepository;
import com.mo.core.repositories.jpa.OrganisationBillingInvoiceRepository;
import com.mo.core.repositories.jpa.OrganisationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class OrganisationBillingService {
    private static final RoundingMode ACCOUNTING_ROUNDING = RoundingMode.HALF_UP;
    private static final int CURRENCY_SCALE = 2;

    private final OrganisationBillingConfigurationRepository configurationRepository;
    private final OrganisationBillingInvoiceRepository invoiceRepository;
    private final BusinessOrderRepository orderRepository;
    private final OrganisationRepository organisationRepository;

    @Transactional
    public void applyPlatformCommissionWhenPaid(BusinessOrder order) {
        if (order.getOrganisation() == null || order.getPlatformCommissionAmount() != null) {
            return;
        }

        LocalDateTime paidAtUtc = order.getPaidAt() == null ? utcNow() : order.getPaidAt();
        OrganisationBillingConfiguration configuration = configurationRepository
                .findFirstByOrganisationIdAndEffectiveAtLessThanEqualOrderByEffectiveAtDesc(
                        order.getOrganisation().getId(), paidAtUtc)
                .orElse(null);
        if (configuration == null) {
            return;
        }

        BigDecimal commission = order.getTotalAmount()
                .multiply(configuration.getCommissionPercent())
                .divide(BigDecimal.valueOf(100), CURRENCY_SCALE, ACCOUNTING_ROUNDING);
        order.setPlatformBillingConfiguration(configuration);
        order.setPlatformCommissionPercent(configuration.getCommissionPercent());
        order.setPlatformCommissionAmount(commission);
        order.setPlatformBillingFrequency(configuration.getBillingFrequency());

        if (configuration.getBillingFrequency() == BillingFrequency.PER_TRANSACTION) {
            createInvoice(List.of(order), BillingFrequency.PER_TRANSACTION, null, null, paidAtUtc);
        }
    }

    @Transactional(readOnly = true)
    public List<BillingConfigurationResponse> getConfigurations() {
        LocalDateTime now = utcNow();
        Map<Long, OrganisationBillingConfiguration> latestByOrganisation = new LinkedHashMap<>();
        configurationRepository.findAllByOrderByOrganisationIdAscEffectiveAtDesc().stream()
                .filter(configuration -> !configuration.getEffectiveAt().isAfter(now))
                .forEach(configuration -> latestByOrganisation.putIfAbsent(
                        configuration.getOrganisation().getId(), configuration));
        return latestByOrganisation.values().stream().map(this::toConfigurationResponse).toList();
    }

    @Transactional
    public BillingConfigurationResponse saveConfiguration(Long organisationId, BillingConfigurationRequest request) {
        Organisation organisation = organisationRepository.findById(organisationId)
                .orElseThrow(() -> new IllegalArgumentException("Organisation introuvable"));
        LocalDateTime effectiveAt = request.getEffectiveAt() == null ? utcNow() : request.getEffectiveAt();
        if (request.getCommissionPercent() == null || request.getCommissionPercent().compareTo(BigDecimal.ZERO) < 0
                || request.getCommissionPercent().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("Le taux de commission doit être compris entre 0 et 100");
        }
        if (request.getBillingFrequency() == null) {
            throw new IllegalArgumentException("La périodicité de facturation est obligatoire");
        }

        OrganisationBillingConfiguration configuration = configurationRepository.save(
                OrganisationBillingConfiguration.builder()
                        .organisation(organisation)
                        .commissionPercent(request.getCommissionPercent().setScale(2, ACCOUNTING_ROUNDING))
                        .billingFrequency(request.getBillingFrequency())
                        .effectiveAt(effectiveAt)
                        .build());
        return toConfigurationResponse(configuration);
    }

    @Transactional(readOnly = true)
    public List<BillingTransactionResponse> getTransactions(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null || !from.isBefore(to)) {
            throw new IllegalArgumentException("Les paramètres from et to sont obligatoires et from doit précéder to");
        }
        return orderRepository.findBilledPaidOrdersBetween(OrderStatus.PAID, from, to).stream()
                .map(this::toTransactionResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<BillingInvoiceResponse> getInvoices() {
        return invoiceRepository.findAllByOrderByCreatedAtDesc().stream().map(this::toInvoiceResponse).toList();
    }

    @Transactional(readOnly = true)
    public BillingInvoiceResponse getInvoice(Long invoiceId) {
        OrganisationBillingInvoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new IllegalArgumentException("Facture introuvable"));
        return toInvoiceResponse(invoice);
    }

    @Transactional
    public BillingInvoiceResponse updateInvoiceStatus(Long invoiceId, BillingInvoiceStatus targetStatus) {
        OrganisationBillingInvoice invoice = invoiceRepository.findById(invoiceId)
                .orElseThrow(() -> new IllegalArgumentException("Facture introuvable"));
        BillingInvoiceStatus currentStatus = invoice.getStatus();
        boolean validTransition = switch (currentStatus) {
            case DRAFT -> targetStatus == BillingInvoiceStatus.ISSUED || targetStatus == BillingInvoiceStatus.VOID;
            case ISSUED, OVERDUE -> targetStatus == BillingInvoiceStatus.PAID || targetStatus == BillingInvoiceStatus.VOID;
            case PAID, VOID -> false;
        };
        if (!validTransition) {
            throw new IllegalArgumentException("Transition de statut de facture non autorisée");
        }
        invoice.setStatus(targetStatus);
        if (targetStatus == BillingInvoiceStatus.PAID) {
            invoice.setPaidAt(utcNow());
        } else if (targetStatus == BillingInvoiceStatus.ISSUED) {
            invoice.setIssuedAt(utcNow());
            invoice.setDueAt(utcNow().plusDays(15));
        }
        return toInvoiceResponse(invoiceRepository.save(invoice));
    }

    @Scheduled(fixedDelay = 300000, initialDelay = 60000)
    @Transactional
    public void generatePeriodicInvoicesAndMarkOverdue() {
        LocalDateTime now = utcNow();
        for (BillingFrequency frequency : List.of(BillingFrequency.DAILY, BillingFrequency.WEEKLY, BillingFrequency.MONTHLY)) {
            Map<InvoiceGroupKey, List<BusinessOrder>> groups = new TreeMap<>();
            for (BusinessOrder order : orderRepository.findUnbilledPaidOrders(OrderStatus.PAID, frequency, now)) {
                LocalDateTime start = periodStart(order.getPaidAt(), frequency);
                LocalDateTime end = periodEnd(start, frequency);
                if (end.isAfter(now)) {
                    continue;
                }
                InvoiceGroupKey key = new InvoiceGroupKey(order.getOrganisation().getId(), order.getCurrency().name(), start);
                groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(order);
            }
            for (List<BusinessOrder> orders : groups.values()) {
                LocalDateTime start = periodStart(orders.get(0).getPaidAt(), frequency);
                createInvoice(orders, frequency, start, periodEnd(start, frequency), now);
            }
        }
        invoiceRepository.findByStatusAndDueAtBefore(BillingInvoiceStatus.ISSUED, now).forEach(invoice -> {
            invoice.setStatus(BillingInvoiceStatus.OVERDUE);
            invoiceRepository.save(invoice);
        });
    }

    private OrganisationBillingInvoice createInvoice(List<BusinessOrder> orders, BillingFrequency frequency,
                                                      LocalDateTime periodStart, LocalDateTime periodEnd,
                                                      LocalDateTime issuedAt) {
        if (orders.isEmpty()) {
            return null;
        }
        BusinessOrder first = orders.get(0);
        BigDecimal revenue = orders.stream().map(BusinessOrder::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal commission = orders.stream().map(BusinessOrder::getPlatformCommissionAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        OrganisationBillingInvoice invoice = invoiceRepository.save(OrganisationBillingInvoice.builder()
                .organisation(first.getOrganisation())
                .billingFrequency(frequency)
                .currency(first.getCurrency())
                .periodStart(periodStart)
                .periodEnd(periodEnd)
                .revenueTotal(revenue.setScale(CURRENCY_SCALE, ACCOUNTING_ROUNDING))
                .commissionTotal(commission.setScale(CURRENCY_SCALE, ACCOUNTING_ROUNDING))
                .status(BillingInvoiceStatus.ISSUED)
                .issuedAt(issuedAt)
                .dueAt(issuedAt.plusDays(15))
                .build());
        orders.forEach(order -> invoice.addLine(OrganisationBillingInvoiceLine.builder()
                .order(order)
                .revenueAmount(order.getTotalAmount())
                .commissionAmount(order.getPlatformCommissionAmount())
                .build()));
        return invoiceRepository.save(invoice);
    }

    private BillingConfigurationResponse toConfigurationResponse(OrganisationBillingConfiguration configuration) {
        return BillingConfigurationResponse.builder()
                .organisationId(configuration.getOrganisation().getId())
                .organisationName(configuration.getOrganisation().getName())
                .commissionPercent(configuration.getCommissionPercent())
                .billingFrequency(configuration.getBillingFrequency())
                .effectiveAt(configuration.getEffectiveAt())
                .build();
    }

    private BillingTransactionResponse toTransactionResponse(BusinessOrder order) {
        return BillingTransactionResponse.builder()
                .orderId(order.getId())
                .organisationId(order.getOrganisation().getId())
                .organisationName(order.getOrganisation().getName())
                .amount(order.getTotalAmount())
                .currency(order.getCurrency())
                .commissionPercent(order.getPlatformCommissionPercent())
                .commissionAmount(order.getPlatformCommissionAmount())
                .paidAt(order.getPaidAt())
                .build();
    }

    private BillingInvoiceResponse toInvoiceResponse(OrganisationBillingInvoice invoice) {
        return BillingInvoiceResponse.builder()
                .id(invoice.getId())
                .organisationId(invoice.getOrganisation().getId())
                .organisationName(invoice.getOrganisation().getName())
                .billingFrequency(invoice.getBillingFrequency())
                .currency(invoice.getCurrency())
                .periodStart(invoice.getPeriodStart())
                .periodEnd(invoice.getPeriodEnd())
                .revenueTotal(invoice.getRevenueTotal())
                .commissionTotal(invoice.getCommissionTotal())
                .status(invoice.getStatus())
                .createdAt(invoice.getCreatedAt())
                .issuedAt(invoice.getIssuedAt())
                .dueAt(invoice.getDueAt())
                .paidAt(invoice.getPaidAt())
                .lines(invoice.getLines().stream().map(line -> BillingInvoiceLineResponse.builder()
                        .orderId(line.getOrder().getId())
                        .revenueAmount(line.getRevenueAmount())
                        .commissionAmount(line.getCommissionAmount())
                        .build()).toList())
                .build();
    }

    private LocalDateTime periodStart(LocalDateTime paidAt, BillingFrequency frequency) {
        LocalDate date = paidAt.toLocalDate();
        return switch (frequency) {
            case DAILY -> date.atStartOfDay();
            case WEEKLY -> date.with(DayOfWeek.MONDAY).atStartOfDay();
            case MONTHLY -> date.withDayOfMonth(1).atStartOfDay();
            case PER_TRANSACTION -> paidAt;
        };
    }

    private LocalDateTime periodEnd(LocalDateTime start, BillingFrequency frequency) {
        return switch (frequency) {
            case DAILY -> start.plusDays(1);
            case WEEKLY -> start.plusWeeks(1);
            case MONTHLY -> start.plusMonths(1);
            case PER_TRANSACTION -> start;
        };
    }

    private LocalDateTime utcNow() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private record InvoiceGroupKey(Long organisationId, String currency, LocalDateTime periodStart)
            implements Comparable<InvoiceGroupKey> {
        @Override
        public int compareTo(InvoiceGroupKey other) {
            int organisationComparison = organisationId.compareTo(other.organisationId);
            if (organisationComparison != 0) return organisationComparison;
            int currencyComparison = currency.compareTo(other.currency);
            return currencyComparison != 0 ? currencyComparison : periodStart.compareTo(other.periodStart);
        }
    }
}
