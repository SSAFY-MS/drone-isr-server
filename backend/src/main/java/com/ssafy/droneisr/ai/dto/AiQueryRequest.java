package com.ssafy.droneisr.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// POST /api/ai/query 요청. 질문 한 개(500자 이하)
public record AiQueryRequest(@NotBlank @Size(max = 500) String question) {
}
