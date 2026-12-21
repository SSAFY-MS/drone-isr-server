package com.ssafy.droneisr.report.client;

import java.time.OffsetDateTime;
import java.util.List;

import com.fasterxml.jackson.annotation.JsonFormat;

// Spring → AI 서버 POST /api/report 요청 본문 (docs specs/04-api.md 3절). alerts는 탐지 시각 최신순, 1건 이상
public record ReportRequest(String droneId, List<Item> alerts) {

    // detectedAt은 "+09:00"이 붙은 ISO-8601 문자열로 보낸다. ObjectMapper 설정에 따라 숫자(epoch)로
    // 나가지 않도록 형식을 여기서 고정한다(AI 서버는 오프셋 없는 시간이나 숫자를 400으로 거절한다)
    public record Item(int trackId, String className, double confidence,
                       @JsonFormat(shape = JsonFormat.Shape.STRING) OffsetDateTime detectedAt) {
    }
}
