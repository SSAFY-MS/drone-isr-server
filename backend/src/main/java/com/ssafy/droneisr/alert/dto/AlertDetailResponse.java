package com.ssafy.droneisr.alert.dto;

import java.time.OffsetDateTime;
import java.util.List;

import com.ssafy.droneisr.alert.domain.ActionType;
import com.ssafy.droneisr.alert.domain.Alert;
import com.ssafy.droneisr.alert.domain.AlertAction;
import com.ssafy.droneisr.alert.domain.AlertStatus;
import com.ssafy.droneisr.common.time.Times;
import com.ssafy.droneisr.report.domain.ReportStatus;
import com.ssafy.droneisr.report.domain.SituationReport;

/** GET /api/alerts/{id}: 경보 + 상황 보고 + 대응 이력 (my-notes 03 문서 5절 제안안). */
public record AlertDetailResponse(
        Long alertId,
        String droneId,
        int trackId,
        int frameId,
        String className,
        double confidence,
        int[] bbox,
        AlertStatus status,
        boolean delayed,
        OffsetDateTime detectedAt,
        OffsetDateTime receivedAt,
        Report report,
        List<Action> actions
) {
    public record Report(String summary, ReportStatus status, Integer latencyMs) {
    }

    public record Action(Long actionId, ActionType actionType, String operator, String memo, OffsetDateTime actedAt) {
    }

    public static AlertDetailResponse of(Alert alert, SituationReport report, List<AlertAction> actions) {
        return new AlertDetailResponse(alert.getId(), alert.getDrone().getDroneId(), alert.getTrackId(),
                alert.getFrameId(), alert.getClassName(), alert.getConfidence(), alert.bboxArray(),
                alert.getStatus(), alert.isDelayed(), Times.kst(alert.getDetectedAt()),
                Times.kst(alert.getReceivedAt()),
                report == null ? null : new Report(report.getSummary(), report.getStatus(), report.getLatencyMs()),
                actions.stream()
                        .map(a -> new Action(a.getId(), a.getActionType(), a.getOperator(), a.getMemo(),
                                Times.kst(a.getActedAt())))
                        .toList());
    }
}
