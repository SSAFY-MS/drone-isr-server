package com.ssafy.droneisr.common.error;

import org.springframework.http.HttpStatus;

/**
 * 오류 응답의 {@code code} 값. 이름은 docs specs/04-api.md 6절과 AI 서버의 코드에 맞춘다.
 */
public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않다"),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "로그인이 필요하다"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "권한이 없다"),
    AI_BUSY(HttpStatus.TOO_MANY_REQUESTS, "다른 AI 질의를 처리하고 있다"),
    AI_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "AI 응답을 받지 못했다"),
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 회원이다"),
    USERNAME_TAKEN(HttpStatus.CONFLICT, "이미 쓰는 아이디다"),
    SELF_CHANGE_NOT_ALLOWED(HttpStatus.CONFLICT, "자기 계정의 권한과 상태는 바꿀 수 없다"),
    ALERT_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 경보다"),
    DRONE_NOT_FOUND(HttpStatus.NOT_FOUND, "없는 드론이다"),
    DRONE_ID_TAKEN(HttpStatus.CONFLICT, "이미 등록된 드론 ID다"),
    DRONE_HAS_ALERTS(HttpStatus.CONFLICT, "경보 기록이 있는 드론은 삭제할 수 없다"),
    VIDEO_CONNECTION_NOT_FOUND(HttpStatus.NOT_FOUND, "연결하지 않은 드론이다"),
    VIDEO_ALREADY_CONNECTED(HttpStatus.CONFLICT, "이미 영상을 연결한 드론이다"),
    VIDEO_CONNECTION_LIMIT(HttpStatus.CONFLICT, "영상 연결이 최대 수에 닿았다"),
    VIDEO_CONNECTION_CONFLICT(HttpStatus.CONFLICT, "다른 사람이 동시에 연결했다. 다시 시도한다"),
    ALERT_ALREADY_HANDLED(HttpStatus.CONFLICT, "이미 처리된 경보다"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "없는 경로다"),
    METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "허용하지 않는 메서드다"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
