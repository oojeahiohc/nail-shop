package com.nailshop.dto.common;

import java.util.List;

// API 오류 응답 형식 통일
public record ErrorResponse(
    String code,
    String message,
    List<FieldError> fieldErrors
) {
    public record FieldError(String field, String message) {}

    public static ErrorResponse of(String code, String message) {
        return new ErrorResponse(code, message, List.of());
    }
}