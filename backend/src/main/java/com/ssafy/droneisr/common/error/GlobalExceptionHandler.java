package com.ssafy.droneisr.common.error;

import lombok.extern.slf4j.Slf4j;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * 예외를 {@code {"code","message"}} 형식으로 바꾸는 단 한 곳.
 * 400은 모두 VALIDATION_FAILED로 통일한다(07-spec-review 9번 제안).
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(BusinessException e) {
        return respond(e.getErrorCode(), e.getMessage());
    }

    /** {@code @Valid} 검증 실패: 첫 번째 필드 오류를 "필드: 이유"로 알려 준다. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleInvalid(MethodArgumentNotValidException e) {
        String message = e.getBindingResult().getFieldErrors().stream()
                .findFirst()
                .map(GlobalExceptionHandler::describe)
                .orElse(ErrorCode.VALIDATION_FAILED.defaultMessage());
        return respond(ErrorCode.VALIDATION_FAILED, message);
    }

    /** JSON 문법 오류, 타입 불일치, 시간 형식 오류(오프셋 없음 등). */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException e) {
        return respond(ErrorCode.VALIDATION_FAILED, "요청 본문을 읽을 수 없다(JSON 형식, 필드 타입, 시간 형식 확인)");
    }

    /** 쿼리 파라미터 타입 오류. 예: {@code status=WRONG}, 잘못된 시간 형식. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException e) {
        return respond(ErrorCode.VALIDATION_FAILED, e.getName() + ": 형식이 올바르지 않다");
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ErrorResponse> handleMissingParam(MissingServletRequestParameterException e) {
        return respond(ErrorCode.VALIDATION_FAILED, e.getParameterName() + ": 필수 값이다");
    }

    /**
     * 없는 경로. 아래 Exception 처리기가 잡으면 500이 되므로 따로 404로 답한다(07-spec-review 22번).
     * 호출한 쪽의 잘못이라 오류 로그를 남기지 않는다.
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNoResource(NoResourceFoundException e) {
        return respond(ErrorCode.NOT_FOUND, "없는 경로다: " + e.getHttpMethod() + " /" + e.getResourcePath());
    }

    /** 경로는 있지만 그 메서드를 받지 않는다. 예: DELETE /api/alerts → 405 */
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotAllowed(HttpRequestMethodNotSupportedException e) {
        return respond(ErrorCode.METHOD_NOT_ALLOWED, "허용하지 않는 메서드다: " + e.getMethod());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception e) {
        log.error("처리하지 못한 예외", e);
        return respond(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.defaultMessage());
    }

    private static ResponseEntity<ErrorResponse> respond(ErrorCode code, String message) {
        return ResponseEntity.status(code.status()).body(ErrorResponse.of(code, message));
    }

    private static String describe(FieldError error) {
        return error.getField() + ": " + error.getDefaultMessage();
    }
}
