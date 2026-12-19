package com.ssafy.droneisr.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcBuilderCustomizer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * API 테스트의 모든 요청에 로그인한 지휘관 토큰을 기본으로 붙인다.
 * 경보, 상태 API 테스트가 로그인 절차를 매번 거치지 않게 하려는 것이다. 로그인 자체는 AuthApiTest가 본다.
 */
@TestConfiguration
public class TestAuthConfig {

    public static final String COMMANDER_NAME = "지휘관A";

    @Bean
    public MockMvcBuilderCustomizer loggedInByDefault() {
        return builder -> builder.defaultRequest(get("/")
                .with(jwt().jwt(token -> token.subject("commander").claim("name", COMMANDER_NAME))));
    }
}
