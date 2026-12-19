package com.ssafy.droneisr.config;

import java.time.Duration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

// application.yml의 auth.* 값. 지휘관 계정 하나와 JWT 서명 키, 유효 시간
@Validated
@ConfigurationProperties(prefix = "auth")
public record AuthProperties(
        @NotBlank String username,
        @NotBlank String password,
        @NotBlank String name,                      // 화면과 대응 이력(operator)에 나오는 이름
        @NotBlank @Size(min = 32) String jwtSecret, // HS256은 32바이트 이상이어야 한다
        @NotNull Duration tokenTtl
) {
}
