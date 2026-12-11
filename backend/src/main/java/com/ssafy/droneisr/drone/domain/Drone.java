package com.ssafy.droneisr.drone.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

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

    private Drone(String droneId, String name) {
        this.droneId = droneId;
        this.name = name;
        this.linkState = LinkState.CONNECTED;
    }

    public static Drone register(String droneId, String name) {
        return new Drone(droneId, name);
    }

    /** 생존 신호를 받았을 때 마지막 수신 시각만 갱신한다. */
    public void touch(Instant seenAt) {
        this.lastSeenAt = seenAt;
    }

    public void changeLinkState(LinkState state) {
        this.linkState = state;
    }
}
