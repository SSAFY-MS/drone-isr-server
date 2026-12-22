package com.ssafy.droneisr.ai.client;

/** AI 응답을 받지 못했다(연결 실패, 시간 초과, 빈 답). 서비스가 503 AI_UNAVAILABLE로 바꾼다. */
public class AiChatFailedException extends RuntimeException {

    public AiChatFailedException(String message) {
        super(message);
    }

    public AiChatFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
