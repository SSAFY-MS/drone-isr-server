package com.ssafy.droneisr.member.dto;

import com.ssafy.droneisr.member.domain.MemberRole;
import com.ssafy.droneisr.member.domain.MemberStatus;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 관리자 → 회원 수정(F1307). 보낸 값만 바꾼다(null은 그대로). 아이디와 가입 시각은 바꿀 수 없다
// status를 ACTIVE로 보내면 탈퇴 처리한 계정을 되살린다
public record MemberUpdateRequest(
        @Size(max = 50) @Pattern(regexp = ".*\\S.*", message = "공백만으로는 안 된다") String name,
        MemberRole role,
        @Size(min = 8, max = 64) String password,
        MemberStatus status
) {
}
