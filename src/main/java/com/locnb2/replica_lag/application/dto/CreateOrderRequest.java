package com.locnb2.replica_lag.application.dto;

import java.util.List;

/**
 * Yêu cầu đặt hoá đơn: danh sách (sản phẩm, số lượng). Khách hàng mua cho chính mình.
 */
public record CreateOrderRequest(List<OrderItemRequest> items) {
}
