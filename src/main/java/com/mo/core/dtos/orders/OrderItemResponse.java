package com.mo.core.dtos.orders;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public class OrderItemResponse {
    private Long id;
    private Long product_id;
    private String product_name;
    private Integer quantity;
    private BigDecimal unit_price;
    private BigDecimal total_price;
}
