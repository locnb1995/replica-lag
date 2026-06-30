package com.locnb2.replica_lag.infras.constant;

/**
 * Tập trung mã lỗi và mô tả lỗi trả về cho client.
 */
public enum ErrorCode {

    SUCCESS("00", "Success"),
    MISSING_REQUIRED_FIELD("01", "Required field is missing"),

    // Auth
    INVALID_CREDENTIALS("10", "Invalid username or password"),
    USERNAME_ALREADY_EXISTS("11", "Username already exists"),
    UNAUTHORIZED("12", "Unauthorized: missing or invalid token"),
    ACCESS_DENIED("13", "You are not allowed to perform this action"),

    // Customer
    INVALID_CUSTOMER_ID("20", "Customer id must contain only characters A-Z and 0-9"),
    INVALID_CUSTOMER_NAME("21", "Customer name must contain only characters A-Z (no accents or special characters)"),
    CUSTOMER_ALREADY_EXISTS("22", "Customer id already exists"),
    CUSTOMER_NOT_FOUND("23", "Customer not found"),

    // Product
    INVALID_PRODUCT_ID("30", "Product id must contain only characters A-Z and 0-9"),
    INVALID_PRODUCT_NAME("31", "Product name is missing"),
    INVALID_PRODUCT_PRICE("32", "Product price must be greater than 0"),
    INVALID_PRODUCT_STOCK("33", "Product stock must be greater than or equal to 0"),
    PRODUCT_ALREADY_EXISTS("34", "Product id already exists"),
    PRODUCT_NOT_FOUND("35", "Product not found"),

    // Order
    EMPTY_ORDER("40", "Order must contain at least one item"),
    INVALID_ORDER_QUANTITY("41", "Order quantity must be greater than 0"),
    INSUFFICIENT_STOCK("42", "Not enough stock for the requested product"),
    ORDER_NOT_FOUND("43", "Order not found"),
    DUPLICATE_ORDER_ITEM("44", "Each product can appear only once per order"),
    ORDER_ALREADY_CANCELLED("45", "Order is already cancelled"),

    TOO_MANY_RETRIES("90", "System is busy due to high contention, please retry"),
    INTERNAL_ERROR("99", "Internal server error");

    private final String code;
    private final String description;

    ErrorCode(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }
}
