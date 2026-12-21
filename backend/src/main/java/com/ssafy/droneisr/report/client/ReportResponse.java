package com.ssafy.droneisr.report.client;

// AI 서버 POST /api/report 200 응답 (docs specs/04-api.md 3절). latencyMs는 AI 서버가 잰 생성 시간
public record ReportResponse(String summary, String model, Integer latencyMs) {
}
