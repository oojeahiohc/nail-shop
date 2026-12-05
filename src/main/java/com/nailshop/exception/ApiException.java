package com.nailshop.exception;

import com.nailshop.dto.common.ErrorResponse;

// 업무 오류 및 응답 상태 전달
public class ApiException extends RuntimeException {

    private final int status;
    private final ErrorResponse error;

    public ApiException(int status, String code, String message) {
        super(message);
        this.status = status;
        this.error = ErrorResponse.of(code, message);
    }

    public int getStatus() {
        return status;
    }

    public ErrorResponse getError() {
        return error;
    }
}