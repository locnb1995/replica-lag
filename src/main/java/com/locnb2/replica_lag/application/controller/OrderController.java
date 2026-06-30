package com.locnb2.replica_lag.application.controller;

import com.locnb2.replica_lag.application.dto.ApiResponse;
import com.locnb2.replica_lag.application.dto.CreateOrderRequest;
import com.locnb2.replica_lag.application.dto.OrderResponse;
import com.locnb2.replica_lag.domain.service.OrderService;
import com.locnb2.replica_lag.infras.entity.OrderEntity;
import com.locnb2.replica_lag.infras.security.SecurityUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * API hoá đơn cho CUSTOMER và ADMIN. Quyền sở hữu được kiểm tra ở tầng service:
 * - CUSTOMER đặt hoá đơn cho chính mình và chỉ xem được hoá đơn của mình.
 * - ADMIN xem/huỷ được mọi hoá đơn.
 */
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    /** Đặt hoá đơn (mua hàng). Khách hàng mua cho chính mình theo token. */
    @PostMapping
    public ApiResponse<OrderResponse> placeOrder(@RequestBody CreateOrderRequest request) {
        OrderEntity order = orderService.placeOrder(SecurityUtils.getCurrentCustomerId(), request.items());
        return ApiResponse.success(OrderResponse.from(order));
    }

    /** Liệt kê hoá đơn: customer thấy của mình, admin thấy tất cả. */
    @GetMapping
    public ApiResponse<List<OrderResponse>> listOrders() {
        List<OrderResponse> orders = orderService
                .listOrders(SecurityUtils.getCurrentCustomerId(), SecurityUtils.isAdmin()).stream()
                .map(OrderResponse::from)
                .toList();
        return ApiResponse.success(orders);
    }

    /** Chi tiết một hoá đơn (chủ sở hữu hoặc admin). */
    @GetMapping("/{orderId}")
    public ApiResponse<OrderResponse> getOrder(@PathVariable Long orderId) {
        OrderEntity order = orderService.getOrder(
                orderId, SecurityUtils.getCurrentCustomerId(), SecurityUtils.isAdmin());
        return ApiResponse.success(OrderResponse.from(order));
    }

    /** Huỷ một hoá đơn (chủ sở hữu hoặc admin) — hoàn lại tồn kho. */
    @PostMapping("/{orderId}/cancel")
    public ApiResponse<OrderResponse> cancelOrder(@PathVariable Long orderId) {
        OrderEntity order = orderService.cancelOrder(
                orderId, SecurityUtils.getCurrentCustomerId(), SecurityUtils.isAdmin());
        return ApiResponse.success(OrderResponse.from(order));
    }
}
