package com.mo.core.dtos.auctions;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;

public record UpdateBidAmountRequest(@JsonProperty("amount") BigDecimal amount) {
}