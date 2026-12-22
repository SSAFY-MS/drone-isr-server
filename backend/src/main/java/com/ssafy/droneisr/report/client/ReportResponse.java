package com.ssafy.droneisr.report.client;

// 보고 문장 생성 결과. latencyMs는 다시 쓰기를 포함한 생성 시간
public record ReportResponse(String summary, String model, Integer latencyMs) {
}
