package com.ssafy.droneisr.auth.dto;

import org.springframework.security.oauth2.jwt.Jwt;

// GET /api/auth/me 200. 새로고침한 대시보드가 보관한 토큰이 아직 유효한지, 누구인지 확인할 때 쓴다
public record MeResponse(String username, String name) {

    public static MeResponse of(Jwt jwt) {
        return new MeResponse(jwt.getSubject(), jwt.getClaimAsString("name"));
    }
}
