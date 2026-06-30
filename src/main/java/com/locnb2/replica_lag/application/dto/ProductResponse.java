package com.locnb2.replica_lag.application.dto;

import com.locnb2.replica_lag.infras.entity.ProductEntity;

import java.math.BigDecimal;

public record ProductResponse(String productId, String name, BigDecimal price, int stock) {

    public static ProductResponse from(ProductEntity entity) {
        return new ProductResponse(entity.getProductId(), entity.getName(), entity.getPrice(), entity.getStock());
    }
}
