package com.mo.core.dtos.billing;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.mo.core.enums.BillingFrequency;
import com.mo.core.enums.BillingInvoiceStatus;
import com.mo.core.enums.Currency;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class BillingInvoiceResponse {
    private Long id;
    private Long organisationId;
    private String organisationName;
    private BillingFrequency billingFrequency;
    private Currency currency;
    private LocalDateTime periodStart;
    private LocalDateTime periodEnd;
    private BigDecimal revenueTotal;
    private BigDecimal commissionTotal;
    private BillingInvoiceStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime issuedAt;
    private LocalDateTime dueAt;
    private LocalDateTime paidAt;
    private List<BillingInvoiceLineResponse> lines;
}
