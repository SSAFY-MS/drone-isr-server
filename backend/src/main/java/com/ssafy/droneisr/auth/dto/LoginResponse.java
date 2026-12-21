package com.ssafy.droneisr.auth.dto;

// 로그인 성공 200. 대시보드는 accessToken을 보관했다가 요청마다 "Authorization: Bearer 토큰"으로 붙인다
public record LoginResponse(String accessToken, String username, String name) {
}
