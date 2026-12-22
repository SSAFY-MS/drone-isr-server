package com.ssafy.droneisr.member.dto;

import com.ssafy.droneisr.member.domain.MemberRole;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 관리자 → 가입 처리(F1305). 아이디, 비밀번호, 이름, 권한 모두 필수다
public record MemberCreateRequest(
        @NotBlank @Pattern(regexp = "^[a-z0-9_]{4,32}$", message = "영문 소문자, 숫자, _로 4~32자") String username,
        @NotBlank @Size(min = 8, max = 64) String password,
        @NotBlank @Size(max = 50) String name,
        @NotNull MemberRole role
) {
}
