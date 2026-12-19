package com.mo.core.model.organisations;

import com.mo.core.enums.BillingFrequency;
import com.mo.core.enums.BillingInvoiceStatus;
import com.mo.core.enums.Currency;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "organisation_billing_invoice", uniqueConstraints = @UniqueConstraint(
        name = "uk_billing_invoice_period_currency",
        columnNames = {"organisation_id", "billing_frequency", "period_start", "currency"}),
        indexes = @Index(name = "idx_billing_invoice_org_created", columnList = "organisation_id,created_at"))
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrganisationBillingInvoice {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organisation_id", nullable = false)
    private Organisation organisation;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_frequency", nullable = false, length = 20)
    private BillingFrequency billingFrequency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Currency currency;

    @Column(name = "period_start")
    private LocalDateTime periodStart;

    @Column(name = "period_end")
    private LocalDateTime periodEnd;

    @Column(name = "revenue_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal revenueTotal;

    @Column(name = "commission_total", nullable = false, precision = 14, scale = 2)
    private BigDecimal commissionTotal;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    @Builder.Default
    private BillingInvoiceStatus status = BillingInvoiceStatus.ISSUED;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "issued_at")
    private LocalDateTime issuedAt;

    @Column(name = "due_at")
    private LocalDateTime dueAt;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Builder.Default
    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrganisationBillingInvoiceLine> lines = new ArrayList<>();

    public void addLine(OrganisationBillingInvoiceLine line) {
        line.setInvoice(this);
        lines.add(line);
    }
}
