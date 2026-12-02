package com.mo.core.model.orders;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.mo.auth.User;
import com.mo.core.enums.PaymentConfirmationStatus;
import com.mo.core.enums.PaymentPartyType;
import com.mo.core.model.organisations.Organisation;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "order_payment_confirmations",
       uniqueConstraints = @UniqueConstraint(name = "uk_order_party", columnNames = {"order_id", "party_type"}),
       indexes = @Index(name = "idx_order_confirmation_order", columnList = "order_id"))
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class PaymentConfirmation {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private BusinessOrder order;

    @Enumerated(EnumType.STRING)
    @Column(name = "party_type", nullable = false, length = 30)
    private PaymentPartyType partyType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "party_user_id")
    private User partyUser;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organisation_id")
    private Organisation organisation;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    @Builder.Default
    private PaymentConfirmationStatus status = PaymentConfirmationStatus.PENDING;

    @Column(columnDefinition = "TEXT")
    private String reason;

    private LocalDateTime actedAt;
}
