package com.ssafy.droneisr.common.error;

/** 모든 오류 응답의 형식: {@code {"code": "...", "message": "..."}} */
public record ErrorResponse(String code, String message) {

    public static ErrorResponse of(ErrorCode code, String message) {
        return new ErrorResponse(code.name(), message);
    }
}
