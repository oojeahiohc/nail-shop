package com.nailshop.exception;

import com.nailshop.dto.common.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

// 서버에서 발생한 예외를 공통 오류 응답으로 반환
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> invalidContentType() {
        return ResponseEntity.badRequest().body(ErrorResponse.of(
                "INVALID_INPUT", "요청 형식이 올바르지 않습니다."));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> internalError(Exception e) {
        // 인증 정보와 내부 SQL을 응답 및 로그에 노출하지 않음
        // log.error("API 처리 실패: {}", e.getClass().getSimpleName());
    	log.error("API 처리 실패", e);
        return ResponseEntity.internalServerError().body(ErrorResponse.of(
                "INTERNAL_ERROR", "서버 처리 중 오류가 발생했습니다."));
    }
    
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> resourceNotFound() {
        return ResponseEntity.status(404).body(
            ErrorResponse.of("NOT_FOUND", "요청한 리소스가 없습니다."));
    }
}