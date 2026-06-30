package com.locnb2.replica_lag.application.dto;

import com.locnb2.replica_lag.infras.entity.OrderEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(Long id, String customerId, BigDecimal totalAmount, String status,
                            Instant createdAt, List<OrderItemResponse> items) {

    public static OrderResponse from(OrderEntity entity) {
        List<OrderItemResponse> items = entity.getItems().stream()
                .map(OrderItemResponse::from)
                .toList();
        return new OrderResponse(entity.getId(), entity.getCustomerId(), entity.getTotalAmount(),
                entity.getStatus(), entity.getCreatedAt(), items);
    }
}
