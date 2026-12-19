package com.mo.core.dtos.billing;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.mo.core.enums.Currency;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class BillingTransactionResponse {
    private Long orderId;
    private Long organisationId;
    private String organisationName;
    private BigDecimal amount;
    private Currency currency;
    private BigDecimal commissionPercent;
    private BigDecimal commissionAmount;
    private LocalDateTime paidAt;
}
