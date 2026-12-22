package com.ssafy.droneisr.member.dto;

import java.time.OffsetDateTime;

import com.ssafy.droneisr.common.time.Times;
import com.ssafy.droneisr.member.domain.Member;
import com.ssafy.droneisr.member.domain.MemberRole;
import com.ssafy.droneisr.member.domain.MemberStatus;

// 회원 목록, 상세, 가입, 수정 응답. 비밀번호 해시는 내보내지 않는다
public record MemberResponse(Long id, String username, String name, MemberRole role, MemberStatus status,
                             OffsetDateTime createdAt, OffsetDateTime updatedAt) {

    public static MemberResponse of(Member m) {
        return new MemberResponse(m.getId(), m.getUsername(), m.getName(), m.getRole(), m.getStatus(),
                Times.kst(m.getCreatedAt()), Times.kst(m.getUpdatedAt()));
    }
}
