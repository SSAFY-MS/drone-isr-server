package com.ssafy.droneisr.config;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.droneisr.common.error.ErrorCode;
import com.ssafy.droneisr.common.error.ErrorResponse;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.SecurityFilterChain;

// 로그인 규칙 (docs specs/04-api.md 1절 인증). 대시보드 요청은 JWT가 있어야 하고, AI 서버가 부르는 경로는 열어 둔다
// 회원 관리 API는 관리자(ADMIN)만 부른다. 권한과 탈퇴 여부는 요청마다 DB에서 본다(MemberAuthenticationConverter)
// JWT 검사는 Spring Security가 제공하는 리소스 서버 기능에 맡긴다(Authorization: Bearer 토큰을 읽고 서명, 만료를 본다)
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http, ObjectMapper objectMapper,
                                           MemberAuthenticationConverter memberConverter) throws Exception {
        AuthenticationEntryPoint unauthorized = (request, response, e) -> {
            // 토큰이 없거나 틀리면 다른 오류와 같은 {code, message} 형식으로 401
            response.setStatus(ErrorCode.UNAUTHORIZED.status().value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            objectMapper.writeValue(response.getWriter(),
                    ErrorResponse.of(ErrorCode.UNAUTHORIZED, ErrorCode.UNAUTHORIZED.defaultMessage()));
        };
        AccessDeniedHandler forbidden = (request, response, e) -> {
            // 로그인은 했지만 권한이 모자라면(지휘관이 회원 관리 API를 부르면) 403
            response.setStatus(ErrorCode.FORBIDDEN.status().value());
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            objectMapper.writeValue(response.getWriter(),
                    ErrorResponse.of(ErrorCode.FORBIDDEN, ErrorCode.FORBIDDEN.defaultMessage()));
        };

        http
                // 쿠키를 쓰지 않고 요청마다 토큰을 헤더에 붙이므로 CSRF 공격 대상이 아니고, 서버 세션도 만들지 않는다
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // AI 서버 경로(로그인 없음)와 로그인 자체
                        .requestMatchers(HttpMethod.POST, "/api/alerts", "/api/heartbeat", "/api/auth/login").permitAll()
                        // STOMP 접속은 HTTP 단계에서 열고, CONNECT 때 토큰을 본다(StompAuthInterceptor)
                        .requestMatchers("/ws", "/error").permitAll()
                        // 회원 관리(F1305~F1308)는 관리자만. 본인 정보는 /api/auth/me로 누구나 본다
                        .requestMatchers("/api/members", "/api/members/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(memberConverter))
                        .authenticationEntryPoint(unauthorized)
                        .accessDeniedHandler(forbidden))
                .exceptionHandling(e -> e.authenticationEntryPoint(unauthorized).accessDeniedHandler(forbidden));
        return http.build();
    }

    // 비밀번호는 BCrypt 해시로만 저장하고 비교한다(MemberService, AuthService)
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // 로그인 성공 때 토큰을 만든다(AuthService)
    @Bean
    public JwtEncoder jwtEncoder(AuthProperties props) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(secretKey(props)));
    }

    // 요청마다 토큰의 서명과 만료를 확인한다(필터와 StompAuthInterceptor)
    @Bean
    public JwtDecoder jwtDecoder(AuthProperties props) {
        return NimbusJwtDecoder.withSecretKey(secretKey(props)).macAlgorithm(MacAlgorithm.HS256).build();
    }

    private static SecretKey secretKey(AuthProperties props) {
        return new SecretKeySpec(props.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }
}
