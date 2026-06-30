package com.locnb2.replica_lag.application.error;

import com.locnb2.replica_lag.application.dto.ApiResponse;
import com.locnb2.replica_lag.domain.exception.BusinessException;
import com.locnb2.replica_lag.infras.constant.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Chuyển ngoại lệ thành response có mã lỗi và mô tả lỗi cho client.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ApiResponse<Void> handleBusinessException(BusinessException ex) {
        ErrorCode errorCode = ex.getErrorCode();
        return new ApiResponse<>(errorCode.getCode(), errorCode.getDescription(), null);
    }

    @ExceptionHandler(Exception.class)
    public ApiResponse<Void> handleUnexpected(Exception ex) {
        log.error("Unexpected error", ex);
        return ApiResponse.of(ErrorCode.INTERNAL_ERROR, null);
    }
}
