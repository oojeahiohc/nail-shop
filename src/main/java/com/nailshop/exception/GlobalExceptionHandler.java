package com.nailshop.exception;

import com.nailshop.dto.common.ErrorResponse;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

// 서버에서 발생한 예외를 공통 오류 응답으로 반환
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log =
            LoggerFactory.getLogger(GlobalExceptionHandler.class);

    // 지원하지 않는 Content-Type 요청 (400)
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorResponse> invalidContentType() {
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("INVALID_INPUT", "요청 형식이 올바르지 않습니다."));
    }

    // 별도로 처리하지 않은 서버 내부 오류 (500)
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> internalError(Exception e) {
        // 서버에 상세 로그 출력, 클라이언트에는 일반 오류 메시지만 반환
        log.error("API 처리 실패", e);

        return ResponseEntity.internalServerError()
                .body(ErrorResponse.of("INTERNAL_ERROR", "서버 처리 중 오류가 발생했습니다."));
    }

    // 존재하지 않는 리소스 요청 (404)
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> resourceNotFound() {
        return ResponseEntity.status(404)
                .body(ErrorResponse.of("NOT_FOUND", "요청한 리소스가 없습니다."));
    }

    // 업무 규칙 위반으로 직접 발생시킨 예외
    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> businessError(ApiException e) {
        return ResponseEntity.status(e.getStatus()).body(e.getError());
    }

    // Bean Validation 입력값 검증 실패 (400)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> invalidInput(MethodArgumentNotValidException e) {

        // 검증에 실패한 필드명과 오류 메시지 추출
        var fields = e.getBindingResult().getFieldErrors().stream()
                .map(error -> new ErrorResponse.FieldError(
                        // Java 필드명을 snake_case 형식으로 변환
                        error.getField()
                                .replaceAll("([a-z0-9])([A-Z])", "$1_$2")
                                .toLowerCase(Locale.ROOT),
                        error.getDefaultMessage()))
                .toList();

        return ResponseEntity.badRequest()
                .body(new ErrorResponse(
                        "INVALID_INPUT", "입력값을 확인해 주세요.", fields));
    }

    // JSON 형식 오류, 파라미터 타입 불일치 및 필수 파라미터 누락 (400)
    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class,
        MissingServletRequestPartException.class
    })
    public ResponseEntity<ErrorResponse> invalidRequest() {
        return ResponseEntity.badRequest()
                .body(ErrorResponse.of("INVALID_INPUT", "요청 형식이 올바르지 않습니다."));
    }
    
    // Multipart 용량 제한 초과 (413)
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErrorResponse> fileTooLarge() {
        return ResponseEntity.status(413)
                .body(ErrorResponse.of("FILE_TOO_LARGE", "사진은 파일당 5MB 이하여야 합니다."));
    }
}