package com.ssafy.droneisr.alert.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.stream.Collectors;

import com.ssafy.droneisr.common.error.BusinessException;
import com.ssafy.droneisr.common.error.ErrorCode;
import com.ssafy.droneisr.drone.domain.Drone;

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
import jakarta.persistence.UniqueConstraint;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 신규 표적 경보. 멱등 키는 droneId + trackId + frameId (UNIQUE)다.
 * bbox는 API에서 [x, y, w, h] 배열, DB에서는 "x,y,w,h" 문자열이다. 변환은 이 클래스에서만 한다.
 */
@Entity
@Table(name = "alert",
        uniqueConstraints = @UniqueConstraint(name = "uq_alert_idempotency",
                columnNames = {"drone_id", "track_id", "frame_id"}),
        indexes = @Index(name = "idx_alert_drone_detected", columnList = "drone_id, detected_at"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "drone_id", nullable = false)
    private Drone drone;

    @Column(name = "track_id", nullable = false)
    private int trackId;

    @Column(name = "frame_id", nullable = false)
    private int frameId;

    @Column(name = "class_name", nullable = false, length = 32)
    private String className;

    @Column(nullable = false)
    private double confidence;

    @Column(nullable = false, length = 64)
    private String bbox;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AlertStatus status;

    // delayed는 MySQL 예약어라 백틱으로 감싼다. Hibernate가 DB에 맞는 따옴표(PostgreSQL "delayed", MySQL `delayed`)로 바꾼다
    @Column(name = "`delayed`", nullable = false)
    private boolean delayed;

    @Column(name = "detected_at", nullable = false)
    private Instant detectedAt;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;

    /**
     * @param delayedThreshold 수신 시각이 탐지 시각보다 이 값을 넘게 늦으면 delayed=true (기본 5초)
     */
    public static Alert create(Drone drone, int trackId, int frameId, String className, double confidence,
                               int[] bbox, Instant detectedAt, Instant receivedAt, Duration delayedThreshold) {
        Alert alert = new Alert();
        alert.drone = drone;
        alert.trackId = trackId;
        alert.frameId = frameId;
        alert.className = className;
        alert.confidence = confidence;
        alert.bbox = toBboxColumn(bbox);
        alert.status = AlertStatus.NEW;
        alert.detectedAt = detectedAt;
        alert.receivedAt = receivedAt;
        alert.delayed = Duration.between(detectedAt, receivedAt).compareTo(delayedThreshold) > 0;
        return alert;
    }

    // 지휘관 대응. NEW일 때만 APPROVED 또는 DISMISSED로 바뀐다. 이미 처리된 경보면 409
    public void handle(ActionType actionType) {
        if (status != AlertStatus.NEW) {
            throw new BusinessException(ErrorCode.ALERT_ALREADY_HANDLED, "이미 처리된 경보다: " + id);
        }
        status = (actionType == ActionType.APPROVE) ? AlertStatus.APPROVED : AlertStatus.DISMISSED;
    }

    /** DB 문자열 "x,y,w,h" → API 배열 [x, y, w, h] */
    public int[] bboxArray() {
        return Arrays.stream(bbox.split(",")).mapToInt(Integer::parseInt).toArray();
    }

    static String toBboxColumn(int[] bbox) {
        if (bbox == null || bbox.length != 4) {
            throw new IllegalArgumentException("bbox는 [x, y, w, h] 4개여야 한다");
        }
        return Arrays.stream(bbox).mapToObj(String::valueOf).collect(Collectors.joining(","));
    }
}
