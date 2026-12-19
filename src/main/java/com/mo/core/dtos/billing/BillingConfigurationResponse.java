package com.mo.core.dtos.billing;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.mo.core.enums.BillingFrequency;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class BillingConfigurationResponse {
    private Long organisationId;
    private String organisationName;
    private BigDecimal commissionPercent;
    private BillingFrequency billingFrequency;
    private LocalDateTime effectiveAt;
}
