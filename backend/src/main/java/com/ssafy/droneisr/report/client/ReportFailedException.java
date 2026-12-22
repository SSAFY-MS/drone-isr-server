package com.ssafy.droneisr.report.client;

// 보고 문장을 만들지 못했다(Ollama 연결 실패, 오류 응답, 제한 시간 초과, 사실이 틀리거나 끝나지 않은 문장).
// Spring은 이유와 상관없이 모은 보고서를 FAILED로 저장하고 다음 바퀴에 다시 요청하지 않는다(04-api 3절)
public class ReportFailedException extends RuntimeException {

    public ReportFailedException(String message) {
        super(message);
    }

    public ReportFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
