package com.ssafy.droneisr.report.client;

import java.time.OffsetDateTime;
import java.util.List;

// 보고 문장 생성의 입력. ReportRecorder가 PENDING 보고서에서 만든다. alerts는 탐지 시각 최신순, 1건 이상, 최대 50건
public record ReportRequest(String droneId, List<Item> alerts) {

    public record Item(int trackId, String className, double confidence, OffsetDateTime detectedAt) {
    }
}
