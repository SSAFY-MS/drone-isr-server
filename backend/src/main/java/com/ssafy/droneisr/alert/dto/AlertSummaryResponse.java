package com.ssafy.droneisr.alert.dto;

import java.time.OffsetDateTime;

import com.ssafy.droneisr.alert.domain.Alert;
import com.ssafy.droneisr.alert.domain.AlertStatus;
import com.ssafy.droneisr.common.time.Times;
import com.ssafy.droneisr.report.domain.ReportStatus;

/** GET /api/alerts 목록의 한 항목 (my-notes 03 문서 5절 제안안). */
public record AlertSummaryResponse(
        Long alertId,
        String droneId,
        int trackId,
        String className,
        double confidence,
        AlertStatus status,
        boolean delayed,
        OffsetDateTime detectedAt,
        ReportStatus reportStatus
) {
    public static AlertSummaryResponse of(Alert alert, ReportStatus reportStatus) {
        return new AlertSummaryResponse(alert.getId(), alert.getDrone().getDroneId(), alert.getTrackId(),
                alert.getClassName(), alert.getConfidence(), alert.getStatus(), alert.isDelayed(),
                Times.kst(alert.getDetectedAt()), reportStatus);
    }
}
