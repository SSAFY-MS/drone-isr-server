package com.ssafy.droneisr.member.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 대시보드 사용자(F1305~F1309). 아이디는 바꿀 수 없고, 이름·권한·비밀번호·상태만 바꾼다.
 * 비밀번호는 BCrypt 해시만 저장한다. 탈퇴는 행을 지우지 않고 INACTIVE로 바꾼다(대응 이력의 operator가 남아 있으므로).
 */
@Entity
@Table(name = "member")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Member {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 32)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false, length = 50)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private MemberRole role;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private MemberStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public static Member join(String username, String passwordHash, String name, MemberRole role, Instant now) {
        Member member = new Member();
        member.username = username;
        member.passwordHash = passwordHash;
        member.name = name;
        member.role = role;
        member.status = MemberStatus.ACTIVE;
        member.createdAt = now;
        member.updatedAt = now;
        return member;
    }

    public boolean isActive() {
        return status == MemberStatus.ACTIVE;
    }

    public void rename(String name, Instant now) {
        this.name = name;
        this.updatedAt = now;
    }

    public void changeRole(MemberRole role, Instant now) {
        this.role = role;
        this.updatedAt = now;
    }

    public void changePassword(String passwordHash, Instant now) {
        this.passwordHash = passwordHash;
        this.updatedAt = now;
    }

    public void changeStatus(MemberStatus status, Instant now) {
        this.status = status;
        this.updatedAt = now;
    }
}
