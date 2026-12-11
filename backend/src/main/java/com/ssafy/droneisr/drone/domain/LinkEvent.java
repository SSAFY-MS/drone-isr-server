package com.ssafy.droneisr.drone.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** LINK_LOST, RECOVERED 전이 이력. 전이가 일어날 때만 한 줄 쌓는다. */
@Entity
@Table(name = "link_event",
        indexes = @Index(name = "idx_link_event_drone_changed", columnList = "drone_id, changed_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LinkEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "drone_id", nullable = false)
    private Drone drone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private LinkEventType state;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    public static LinkEvent of(Drone drone, LinkEventType state, Instant changedAt) {
        LinkEvent event = new LinkEvent();
        event.drone = drone;
        event.state = state;
        event.changedAt = changedAt;
        return event;
    }
}
