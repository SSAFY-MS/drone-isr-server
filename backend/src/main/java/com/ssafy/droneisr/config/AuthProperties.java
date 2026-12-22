package com.ssafy.droneisr.config;

import java.time.Duration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

// application.yml의 auth.* 값. 처음 기동할 때 만들 지휘관·관리자 계정(MemberSeeder)과 JWT 서명 키, 유효 시간
// 계정이 DB(member)에 생긴 뒤에는 로그인이 DB를 본다. 여기 비밀번호를 바꿔도 이미 있는 계정은 그대로다
@Validated
@ConfigurationProperties(prefix = "auth")
public record AuthProperties(
        @NotBlank String username,                  // 지휘관(COMMANDER)
        @NotBlank String password,
        @NotBlank String name,                      // 화면과 대응 이력(operator)에 나오는 이름
        @NotBlank String adminUsername,             // 관리자(ADMIN). 회원 관리를 한다
        @NotBlank String adminPassword,
        @NotBlank String adminName,
        @NotBlank @Size(min = 32) String jwtSecret, // HS256은 32바이트 이상이어야 한다
        @NotNull Duration tokenTtl
) {
}
