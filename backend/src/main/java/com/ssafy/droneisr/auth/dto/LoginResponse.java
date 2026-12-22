package com.ssafy.droneisr.auth.dto;

import com.ssafy.droneisr.member.domain.MemberRole;

// 로그인 성공 200. 대시보드는 accessToken을 보관했다가 요청마다 "Authorization: Bearer 토큰"으로 붙인다
// role로 회원 관리 메뉴를 보일지 정한다(실제 막는 것은 서버다)
public record LoginResponse(String accessToken, String username, String name, MemberRole role) {
}
