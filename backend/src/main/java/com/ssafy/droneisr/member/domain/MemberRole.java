package com.ssafy.droneisr.member.domain;

/** 권한. ADMIN은 회원 관리(/api/members)까지, COMMANDER는 관제 화면만 쓴다. */
public enum MemberRole {
    ADMIN,
    COMMANDER
}
