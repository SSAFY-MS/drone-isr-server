package com.ssafy.droneisr.auth.dto;

import com.ssafy.droneisr.member.domain.Member;
import com.ssafy.droneisr.member.domain.MemberRole;

// GET /api/auth/me 200. 로그인한 본인의 아이디, 이름, 권한(F1306). 본인이 볼 수 있는 정보는 이것뿐이다
// 다른 회원의 정보와 상태는 관리자만 /api/members로 본다
public record MeResponse(String username, String name, MemberRole role) {

    public static MeResponse of(Member member) {
        return new MeResponse(member.getUsername(), member.getName(), member.getRole());
    }
}
