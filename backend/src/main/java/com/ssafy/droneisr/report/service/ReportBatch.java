package com.ssafy.droneisr.report.service;

import java.util.List;

import com.ssafy.droneisr.report.client.ReportRequest;

/**
 * 보고 호출 한 번의 묶음. 호출 직전에 모은 PENDING 보고서 전부(reportIds)와, 그중 최신 최대 50건으로 만든 요청.
 * 결과 문장은 reportIds 전부에 저장한다. 호출 중에 새로 저장된 경보는 여기에 없으므로 다음 호출로 간다.
 */
public record ReportBatch(String droneId, List<Long> reportIds, ReportRequest request) {

    public ReportBatch {
        reportIds = List.copyOf(reportIds);
    }
}
