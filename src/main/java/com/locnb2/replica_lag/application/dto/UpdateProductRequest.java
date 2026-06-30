package com.locnb2.replica_lag.application.dto;

import java.math.BigDecimal;

/**
 * Cập nhật sản phẩm. Các trường null được bỏ qua (chỉ cập nhật trường được gửi lên).
 */
public record UpdateProductRequest(String name, BigDecimal price, Integer stock) {
}
