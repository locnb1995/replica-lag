package com.locnb2.replica_lag.application.dto;

import com.locnb2.replica_lag.infras.constant.ErrorCode;

/**
 * Cấu trúc response thống nhất trả về client: mã lỗi, mô tả lỗi và dữ liệu.
 */
public record ApiResponse<T>(String code, String desc, T data) {

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getDescription(), data);
    }

    public static ApiResponse<Void> success() {
        return new ApiResponse<>(ErrorCode.SUCCESS.getCode(), ErrorCode.SUCCESS.getDescription(), null);
    }

    public static <T> ApiResponse<T> of(ErrorCode errorCode, T data) {
        return new ApiResponse<>(errorCode.getCode(), errorCode.getDescription(), data);
    }
}
