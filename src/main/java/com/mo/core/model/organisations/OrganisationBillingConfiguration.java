package com.mo.core.model.organisations;

import com.mo.core.enums.BillingFrequency;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "organisation_billing_configuration", uniqueConstraints = {
        @UniqueConstraint(name = "uk_org_billing_effective_at", columnNames = {"organisation_id", "effective_at"})
}, indexes = @Index(name = "idx_org_billing_effective", columnList = "organisation_id,effective_at"))
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrganisationBillingConfiguration {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organisation_id", nullable = false)
    private Organisation organisation;

    @Column(name = "commission_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal commissionPercent;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_frequency", nullable = false, length = 20)
    private BillingFrequency billingFrequency;

    @Column(name = "effective_at", nullable = false)
    private LocalDateTime effectiveAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
