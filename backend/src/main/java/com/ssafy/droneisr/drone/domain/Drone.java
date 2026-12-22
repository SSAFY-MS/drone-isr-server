package com.ssafy.droneisr.drone.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import com.ssafy.droneisr.member.domain.Member;

/**
 * 드론(도메인 데이터, F1301~F1304). 드론 ID는 바꿀 수 없고, 이름·모델·메모만 바꾼다.
 * 등록한 회원(registeredBy)을 남긴다. 기동 때 넣은 초기 드론은 등록자가 없다(null).
 */
@Entity
@Table(name = "drone")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Drone {

    @Id
    @Column(name = "drone_id", length = 32)
    private String droneId;

    @Column(nullable = false, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "link_state", nullable = false, length = 16)
    private LinkState linkState;

    @Column(name = "last_seen_at")
    private Instant lastSeenAt;

    @Column(length = 50)
    private String model;          // 기체 모델. 선택

    @Column(length = 200)
    private String memo;           // 메모. 선택

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "registered_by_id")
    private Member registeredBy;   // 등록한 회원. 초기 드론은 null

    @Column(name = "created_at")
    private Instant createdAt;     // 이 컬럼을 추가하기 전에 있던 드론은 null

    @Column(name = "updated_at")
    private Instant updatedAt;

    private Drone(String droneId, String name, String model, String memo, Member registeredBy, Instant now) {
        this.droneId = droneId;
        this.name = name;
        this.model = model;
        this.memo = memo;
        this.registeredBy = registeredBy;
        this.linkState = LinkState.CONNECTED;
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** 기동 때 넣는 초기 드론(등록자 없음). */
    public static Drone seed(String droneId, Instant now) {
        return new Drone(droneId, droneId, null, null, null, now);
    }

    /** 회원이 드론 관리 화면에서 등록한다. */
    public static Drone register(String droneId, String name, String model, String memo, Member registeredBy, Instant now) {
        return new Drone(droneId, name, model, memo, registeredBy, now);
    }

    /** 수정(F1303). 드론 ID, 등록자, 연결 상태는 바꾸지 않는다. */
    public void edit(String name, String model, String memo, Instant now) {
        this.name = name;
        this.model = model;
        this.memo = memo;
        this.updatedAt = now;
    }

    /** 생존 신호를 받았을 때 마지막 수신 시각만 갱신한다. */
    public void touch(Instant seenAt) {
        this.lastSeenAt = seenAt;
    }

    public void changeLinkState(LinkState state) {
        this.linkState = state;
    }
}
