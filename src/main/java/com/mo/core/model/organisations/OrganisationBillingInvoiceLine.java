package com.mo.core.model.organisations;

import com.mo.core.model.orders.BusinessOrder;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Entity
@Table(name = "organisation_billing_invoice_line", uniqueConstraints = @UniqueConstraint(
        name = "uk_billing_invoice_line_order", columnNames = "business_order_id"))
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrganisationBillingInvoiceLine {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private OrganisationBillingInvoice invoice;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "business_order_id", nullable = false, unique = true)
    private BusinessOrder order;

    @Column(name = "revenue_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal revenueAmount;

    @Column(name = "commission_amount", nullable = false, precision = 14, scale = 2)
    private BigDecimal commissionAmount;
}
