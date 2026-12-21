package com.ssafy.droneisr.report.client;

// 보고 호출이 200 문장으로 끝나지 않았다(400·502·503·504, 제한 시간 초과, 연결 실패, 빈 문장).
// Spring은 이유와 상관없이 모은 보고서를 FAILED로 저장하고 다시 요청하지 않는다(04-api 3절, 6절)
public class ReportFailedException extends RuntimeException {

    public ReportFailedException(String message) {
        super(message);
    }

    public ReportFailedException(String message, Throwable cause) {
        super(message, cause);
    }
}
