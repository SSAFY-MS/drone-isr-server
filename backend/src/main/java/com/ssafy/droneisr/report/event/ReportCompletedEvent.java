package com.ssafy.droneisr.report.event;

import java.util.List;

import com.ssafy.droneisr.report.domain.ReportStatus;

// 보고 호출 한 번의 결과가 저장됐다. 커밋 뒤 /topic/reports로 한 번 보낸다(ReportPushListener)
// status는 DONE 또는 FAILED, FAILED면 summary는 null
public record ReportCompletedEvent(String droneId, List<Long> alertIds, String summary, ReportStatus status) {

    public ReportCompletedEvent {
        alertIds = List.copyOf(alertIds);
    }
}
