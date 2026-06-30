package com.locnb2.replica_lag.application.dto;

import java.math.BigDecimal;

public record CreateProductRequest(String productId, String name, BigDecimal price, Integer stock) {
}
