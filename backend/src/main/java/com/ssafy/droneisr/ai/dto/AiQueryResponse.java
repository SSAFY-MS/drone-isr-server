package com.ssafy.droneisr.ai.dto;

import java.util.List;

// POST /api/ai/query 응답. scopes는 이번 답이 참고한 자료, restricted는 권한 때문에 넣지 않은 자료(화면 안내용)
public record AiQueryResponse(String answer, List<String> scopes, List<String> restricted, String model, int latencyMs) {
}
