package com.ssafy.droneisr.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * 로그인 규칙(SecurityConfig): 대시보드 API는 유효한 JWT가 있어야 하고, AI 서버 경로는 토큰 없이 받는다.
 * 토큰은 서버의 JwtEncoder로 직접 만든다(로그인 API와 상관없이 검사 규칙만 본다).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityApiTest {

    @Autowired MockMvc mvc;
    @Autowired JwtEncoder jwtEncoder;

    @Test
    void 유효한_토큰이면_대시보드_API를_부를_수_있다() throws Exception {
        mvc.perform(get("/api/drones/status").header("Authorization", "Bearer " + token(Instant.now().plusSeconds(60))))
                .andExpect(status().isOk());
    }

    @Test
    void 토큰이_없으면_401_UNAUTHORIZED다() throws Exception {
        mvc.perform(get("/api/alerts"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void 서명이_틀리거나_만료된_토큰은_401이다() throws Exception {
        mvc.perform(get("/api/drones/status").header("Authorization", "Bearer not-a-token"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/drones/status").header("Authorization", "Bearer " + token(Instant.now().minusSeconds(120))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void AI_서버가_부르는_경보와_연결_상태_신호는_토큰_없이_받는다() throws Exception {
        mvc.perform(post("/api/alerts").contentType(MediaType.APPLICATION_JSON).content(alertJson()))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/heartbeat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"droneId\":\"UAV-01\",\"streamOk\":true,\"fps\":14.2}"))
                .andExpect(status().isNoContent());
    }

    // ── 보조 ───────────────────────────────────────────────

    // 서버 키로 서명한 토큰. expiresAt을 과거로 주면 만료된 토큰이다
    private String token(Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("commander").claim("name", "지휘관A")
                .issuedAt(expiresAt.minus(Duration.ofHours(1))).expiresAt(expiresAt)
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    // 이 테스트는 실제 시계를 쓰므로 지금 시각으로 탐지 시각을 만든다(지연 판정이 섞이지 않게)
    private static String alertJson() {
        String now = OffsetDateTime.now(ZoneOffset.ofHours(9)).toString();
        return """
                {"droneId":"UAV-01","trackId":%d,"className":"car","confidence":0.91,
                 "bbox":[412,220,64,38],"frameId":%d,"detectedAt":"%s"}
                """.formatted((int) (System.nanoTime() % 100000), (int) (System.nanoTime() % 1000000), now);
    }
}
