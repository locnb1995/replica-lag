package com.locnb2.replica_lag.infras.constant;

/**
 * Các biểu thức chính quy dùng để kiểm tra dữ liệu đầu vào.
 */
public final class ValidationPattern {

    private ValidationPattern() {
    }

    /** id (customer_id, product_id) chỉ chấp nhận A-Z và 0-9. */
    public static final String ID = "^[A-Z0-9]+$";

    /** Tên (customer_name) chỉ chấp nhận A-Z và khoảng trắng (không dấu tiếng Việt, không ký tự đặc biệt). */
    public static final String NAME = "^[A-Z ]+$";
}
