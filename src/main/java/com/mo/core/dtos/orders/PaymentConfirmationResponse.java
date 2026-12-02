package com.mo.core.dtos.orders;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.mo.core.enums.PaymentConfirmationStatus;
import com.mo.core.enums.PaymentPartyType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class PaymentConfirmationResponse {
    private PaymentPartyType party_type;
    private Long party_user_id;
    private Long organisation_id;
    private PaymentConfirmationStatus status;
    private String reason;
    private LocalDateTime acted_at;
}
