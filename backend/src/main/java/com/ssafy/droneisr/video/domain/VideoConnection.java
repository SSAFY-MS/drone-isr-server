package com.ssafy.droneisr.video.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import com.ssafy.droneisr.drone.domain.Drone;
import com.ssafy.droneisr.member.domain.Member;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 영상 연결(F13). 드론 등록과 따로 등록하며, 연결한 드론만 관제 화면에 영상이 나온다.
 * 칸 번호(slot)는 1부터 최대 연결 수까지다. slot이 유일해서 동시에 등록해도 최대 수를 넘지 않는다.
 */
@Entity
@Table(name = "video_connection", uniqueConstraints = {
        @UniqueConstraint(name = "uq_video_connection_drone", columnNames = "drone_id"),
        @UniqueConstraint(name = "uq_video_connection_slot", columnNames = "slot")})
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VideoConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "drone_id", nullable = false)
    private Drone drone;

    @Column(nullable = false)
    private int slot;

    @Column(name = "stream_url", nullable = false, length = 200)
    private String streamUrl;      // AI 서버 주소. 화면이 {streamUrl}/stream/{droneId}로 영상을 받는다

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registered_by_id", nullable = false)
    private Member registeredBy;   // 연결한 회원

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static VideoConnection of(Drone drone, int slot, String streamUrl, Member registeredBy, Instant now) {
        VideoConnection c = new VideoConnection();
        c.drone = drone;
        c.slot = slot;
        c.streamUrl = streamUrl;
        c.registeredBy = registeredBy;
        c.createdAt = now;
        return c;
    }
}
