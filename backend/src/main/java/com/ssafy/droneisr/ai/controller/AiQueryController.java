package com.ssafy.droneisr.ai.controller;

import com.ssafy.droneisr.ai.dto.AiQueryRequest;
import com.ssafy.droneisr.ai.dto.AiQueryResponse;
import com.ssafy.droneisr.ai.service.AiQueryService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// AI 질의·응답(F1310). 로그인한 사람이 부르고, 답은 그 사람의 권한이 볼 수 있는 자료만으로 만든다
@RestController
@RequiredArgsConstructor
public class AiQueryController {

    private final AiQueryService aiQueryService;

    @PostMapping("/api/ai/query")
    public AiQueryResponse ask(@Valid @RequestBody AiQueryRequest request, @AuthenticationPrincipal Jwt jwt) {
        return aiQueryService.ask(request.question(), jwt.getSubject());
    }
}
