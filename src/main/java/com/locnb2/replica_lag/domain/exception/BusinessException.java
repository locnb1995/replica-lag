package com.locnb2.replica_lag.domain.exception;

import com.locnb2.replica_lag.infras.constant.ErrorCode;

/**
 * Ngoại lệ nghiệp vụ mang theo mã lỗi để tầng application chuyển thành response cho client.
 */
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getDescription());
        this.errorCode = errorCode;
    }

    public ErrorCode getErrorCode() {
        return errorCode;
    }
}
