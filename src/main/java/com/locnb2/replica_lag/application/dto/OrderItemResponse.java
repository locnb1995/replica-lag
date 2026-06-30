package com.locnb2.replica_lag.application.dto;

import com.locnb2.replica_lag.infras.entity.OrderItemEntity;

import java.math.BigDecimal;

public record OrderItemResponse(String productId, int quantity, BigDecimal unitPrice, BigDecimal lineAmount) {

    public static OrderItemResponse from(OrderItemEntity entity) {
        return new OrderItemResponse(entity.getProductId(), entity.getQuantity(),
                entity.getUnitPrice(), entity.getLineAmount());
    }
}
