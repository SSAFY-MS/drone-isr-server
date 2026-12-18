package com.ssafy.droneisr.alert.dto;

import java.time.OffsetDateTime;

import com.ssafy.droneisr.alert.domain.Alert;
import com.ssafy.droneisr.alert.domain.AlertStatus;
import com.ssafy.droneisr.common.time.Times;

// /topic/alerts로 보내는 내용 (docs specs/04-api.md 5절). 신규 경보와 대응 결과(B05)에 같은 형식을 쓴다
public record AlertPushMessage(
        Long alertId,
        String droneId,
        int trackId,
        String className,
        double confidence,
        AlertStatus status,
        boolean delayed,
        OffsetDateTime detectedAt   // +09:00
) {
    public static AlertPushMessage of(Alert alert) {
        return new AlertPushMessage(
                alert.getId(),
                alert.getDrone().getDroneId(),
                alert.getTrackId(),
                alert.getClassName(),
                alert.getConfidence(),
                alert.getStatus(),
                alert.isDelayed(),
                Times.kst(alert.getDetectedAt())
        );
    }
}
