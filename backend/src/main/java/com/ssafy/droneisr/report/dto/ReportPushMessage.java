package com.ssafy.droneisr.report.dto;

import java.util.List;

import com.ssafy.droneisr.report.domain.ReportStatus;
import com.ssafy.droneisr.report.event.ReportCompletedEvent;

// /topic/reports로 보내는 내용 (docs specs/04-api.md 5절). 보고 호출 한 번에 한 번 보낸다(07-spec-review 17번)
public record ReportPushMessage(String droneId, List<Long> alertIds, String summary, ReportStatus status) {

    public static ReportPushMessage of(ReportCompletedEvent event) {
        return new ReportPushMessage(event.droneId(), event.alertIds(), event.summary(), event.status());
    }
}
