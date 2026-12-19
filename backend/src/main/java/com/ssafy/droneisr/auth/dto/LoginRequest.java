package com.ssafy.droneisr.auth.dto;

import jakarta.validation.constraints.NotBlank;

// 대시보드 로그인 화면 → 아이디, 비밀번호
public record LoginRequest(@NotBlank String username, @NotBlank String password) {
}
