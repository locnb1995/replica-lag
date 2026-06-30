package com.locnb2.replica_lag.infras.constant;

/**
 * Trạng thái hoá đơn (order).
 * - PLACED: đã đặt thành công (đã trừ tồn kho).
 * - CANCELLED: đã huỷ (hoàn lại tồn kho).
 */
public final class OrderStatus {

    private OrderStatus() {
    }

    public static final String PLACED = "PLACED";
    public static final String CANCELLED = "CANCELLED";
}
