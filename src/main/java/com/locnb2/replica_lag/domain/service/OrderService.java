package com.locnb2.replica_lag.domain.service;

import com.locnb2.replica_lag.application.dto.OrderItemRequest;
import com.locnb2.replica_lag.domain.exception.BusinessException;
import com.locnb2.replica_lag.infras.constant.ErrorCode;
import com.locnb2.replica_lag.infras.constant.OrderStatus;
import com.locnb2.replica_lag.infras.entity.OrderEntity;
import com.locnb2.replica_lag.infras.entity.OrderItemEntity;
import com.locnb2.replica_lag.infras.entity.ProductEntity;
import com.locnb2.replica_lag.infras.repository.OrderRepository;
import com.locnb2.replica_lag.infras.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Nghiệp vụ hoá đơn (order).
 * - Khách hàng đặt hoá đơn cho chính mình và chỉ xem được hoá đơn của mình.
 * - ADMIN xem được mọi hoá đơn.
 * - Ghi (đặt/huỷ) vào primary; đọc (xem) từ replica (readOnly).
 */
@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;

    public OrderService(OrderRepository orderRepository, ProductRepository productRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
    }

    /**
     * Đặt hoá đơn. Trừ tồn kho nguyên tử theo từng dòng (UPDATE ... WHERE stock >= qty)
     * nên không bán quá khi nhiều khách mua song song. Toàn bộ chạy trong một transaction trên primary.
     */
    @Transactional
    public OrderEntity placeOrder(String customerId, List<OrderItemRequest> items) {
        if (items == null || items.isEmpty()) {
            throw new BusinessException(ErrorCode.EMPTY_ORDER);
        }

        Set<String> seen = new HashSet<>();
        OrderEntity order = new OrderEntity(customerId, BigDecimal.ZERO, OrderStatus.PLACED, Instant.now());
        BigDecimal total = BigDecimal.ZERO;

        for (OrderItemRequest item : items) {
            String productId = item.productId();
            Integer quantity = item.quantity();

            if (productId == null || productId.isBlank()) {
                throw new BusinessException(ErrorCode.MISSING_REQUIRED_FIELD);
            }
            if (quantity == null || quantity <= 0) {
                throw new BusinessException(ErrorCode.INVALID_ORDER_QUANTITY);
            }
            if (!seen.add(productId)) {
                throw new BusinessException(ErrorCode.DUPLICATE_ORDER_ITEM);
            }

            // Đọc sản phẩm để lấy đơn giá + xác nhận tồn tại (giá bất biến trong transaction này).
            ProductEntity product = productRepository.findById(productId)
                    .orElseThrow(() -> new BusinessException(ErrorCode.PRODUCT_NOT_FOUND));

            // Trừ tồn kho nguyên tử; 0 dòng nghĩa là không đủ hàng (đã xác nhận tồn tại ở trên).
            if (productRepository.decreaseStock(productId, quantity) != 1) {
                throw new BusinessException(ErrorCode.INSUFFICIENT_STOCK);
            }

            BigDecimal unitPrice = product.getPrice();
            BigDecimal lineAmount = unitPrice.multiply(BigDecimal.valueOf(quantity));
            order.addItem(new OrderItemEntity(productId, quantity, unitPrice, lineAmount));
            total = total.add(lineAmount);
        }

        order.setTotalAmount(total);
        return orderRepository.save(order);
    }

    /** Danh sách hoá đơn: admin xem tất cả, customer chỉ xem của mình. */
    @Transactional(readOnly = true)
    public List<OrderEntity> listOrders(String callerCustomerId, boolean isAdmin) {
        return isAdmin
                ? orderRepository.findAllByOrderByIdDesc()
                : orderRepository.findByCustomerIdOrderByIdDesc(callerCustomerId);
    }

    /** Chi tiết một hoá đơn, có kiểm tra quyền (chủ sở hữu hoặc admin). */
    @Transactional(readOnly = true)
    public OrderEntity getOrder(Long orderId, String callerCustomerId, boolean isAdmin) {
        OrderEntity order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        ensureAccess(order, callerCustomerId, isAdmin);
        return order;
    }

    /**
     * Huỷ hoá đơn (chủ sở hữu hoặc admin): hoàn lại tồn kho và đổi trạng thái sang CANCELLED.
     */
    @Transactional
    public OrderEntity cancelOrder(Long orderId, String callerCustomerId, boolean isAdmin) {
        OrderEntity order = orderRepository.findWithItemsById(orderId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ORDER_NOT_FOUND));
        ensureAccess(order, callerCustomerId, isAdmin);

        if (OrderStatus.CANCELLED.equals(order.getStatus())) {
            throw new BusinessException(ErrorCode.ORDER_ALREADY_CANCELLED);
        }

        for (OrderItemEntity item : order.getItems()) {
            productRepository.increaseStock(item.getProductId(), item.getQuantity());
        }
        order.setStatus(OrderStatus.CANCELLED);
        return orderRepository.save(order);
    }

    /** Admin được phép tất cả; customer chỉ được trên hoá đơn của mình. */
    private void ensureAccess(OrderEntity order, String callerCustomerId, boolean isAdmin) {
        if (isAdmin) {
            return;
        }
        if (callerCustomerId == null || !callerCustomerId.equals(order.getCustomerId())) {
            throw new BusinessException(ErrorCode.ACCESS_DENIED);
        }
    }
}
