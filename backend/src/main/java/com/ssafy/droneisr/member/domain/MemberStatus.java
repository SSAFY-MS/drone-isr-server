package com.ssafy.droneisr.member.domain;

/** 계정 상태. INACTIVE(탈퇴 처리)는 로그인할 수 없고, 이미 받은 토큰도 다음 요청부터 막힌다. */
public enum MemberStatus {
    ACTIVE,
    INACTIVE
}
