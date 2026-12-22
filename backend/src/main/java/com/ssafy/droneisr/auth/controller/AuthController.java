package com.ssafy.droneisr.auth.controller;

import com.ssafy.droneisr.auth.dto.LoginRequest;
import com.ssafy.droneisr.auth.dto.LoginResponse;
import com.ssafy.droneisr.auth.dto.MeResponse;
import com.ssafy.droneisr.auth.service.AuthService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 대시보드 로그인 입구 (docs specs/04-api.md 2절)
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    // 맞으면 200 {accessToken, username, name, role}, 틀리거나 탈퇴한 계정이면 401
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    // 서버는 토큰을 저장하지 않으므로 지울 것이 없다. 대시보드가 보관한 토큰을 버리면 로그아웃이다
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent().build();
    }

    // 본인의 아이디, 이름, 권한(F1306). @AuthenticationPrincipal은 필터가 검사를 마친 토큰이다
    @GetMapping("/me")
    public MeResponse me(@AuthenticationPrincipal Jwt jwt) {
        return authService.me(jwt.getSubject());
    }
}
