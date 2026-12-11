package com.ssafy.droneisr.alert.dto;

import java.time.OffsetDateTime;

import com.ssafy.droneisr.alert.domain.AlertStatus;

/**
 * GET /api/alerts의 필터. 모든 값은 선택이고, 비어 있으면 그 조건을 걸지 않는다.
 * from, to는 탐지 시각 기준이며 양 끝을 포함한다.
 * 쿼리 문자열의 '+'는 공백으로 읽히므로 프런트는 encodeURIComponent로 보내야 한다(+09:00 → %2B09:00).
 */
public record AlertSearchCondition(String droneId, AlertStatus status, OffsetDateTime from, OffsetDateTime to) {
}
