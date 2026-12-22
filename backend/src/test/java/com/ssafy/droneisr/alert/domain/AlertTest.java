package com.ssafy.droneisr.alert.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import com.ssafy.droneisr.common.error.BusinessException;
import com.ssafy.droneisr.common.error.ErrorCode;
import com.ssafy.droneisr.drone.domain.Drone;

import org.junit.jupiter.api.Test;

class AlertTest {

    private static final Instant DETECTED = Instant.parse("2026-12-07T06:05:12Z");
    private static final Duration THRESHOLD = Duration.ofSeconds(5);
    private static final Drone DRONE = Drone.seed("UAV-01", java.time.Instant.EPOCH);

    @Test
    void 탐지보다_8초_늦게_받으면_지연이다() {
        assertThat(receivedAfter(Duration.ofSeconds(8)).isDelayed()).isTrue();
    }

    @Test
    void 정확히_5초_늦은_것은_지연이_아니다() {
        // 명세: "5초 넘게" 늦으면 지연
        assertThat(receivedAfter(Duration.ofSeconds(5)).isDelayed()).isFalse();
    }

    @Test
    void 새_경보는_NEW_상태다() {
        assertThat(receivedAfter(Duration.ZERO).getStatus()).isEqualTo(AlertStatus.NEW);
    }

    @Test
    void bbox가_4개가_아니면_거부한다() {
        assertThatThrownBy(() -> Alert.create(DRONE, 7, 142, "car", 0.91, new int[]{1, 2, 3},
                DETECTED, DETECTED, THRESHOLD))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void 승인하면_APPROVED_무시하면_DISMISSED다() {
        Alert approved = receivedAfter(Duration.ZERO);
        approved.handle(ActionType.APPROVE);
        assertThat(approved.getStatus()).isEqualTo(AlertStatus.APPROVED);

        Alert dismissed = receivedAfter(Duration.ZERO);
        dismissed.handle(ActionType.DISMISS);
        assertThat(dismissed.getStatus()).isEqualTo(AlertStatus.DISMISSED);
    }

    @Test
    void 이미_처리된_경보는_다시_대응할_수_없고_상태도_그대로다() {
        Alert alert = receivedAfter(Duration.ZERO);
        alert.handle(ActionType.APPROVE);

        assertThatThrownBy(() -> alert.handle(ActionType.DISMISS))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getErrorCode())
                .isEqualTo(ErrorCode.ALERT_ALREADY_HANDLED);
        assertThat(alert.getStatus()).isEqualTo(AlertStatus.APPROVED);
    }

    private static Alert receivedAfter(Duration delay) {
        return Alert.create(DRONE, 7, 142, "car", 0.91, new int[]{412, 220, 64, 38},
                DETECTED, DETECTED.plus(delay), THRESHOLD);
    }
}
