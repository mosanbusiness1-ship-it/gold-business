package com.mo.core.dtos.orders;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.mo.core.enums.Currency;
import com.mo.core.enums.OrderStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class OrderResponse {
    private Long id;
    private Long buyer_id;
    private String buyer_name;
    private Long seller_id;
    private String seller_name;
    private Long organisation_id;
    private String organisation_name;
    private Long need_id;
    private Long auction_id;
    private List<OrderItemResponse> items;
    private List<PaymentConfirmationResponse> payment_confirmations;
    private BigDecimal total_amount;
    private Currency currency;
    private OrderStatus status;
    private LocalDateTime created_at;
    private LocalDateTime updated_at;
    private LocalDateTime paid_at;
    private LocalDateTime cancelled_at;
    private String cancellation_reason;
}
