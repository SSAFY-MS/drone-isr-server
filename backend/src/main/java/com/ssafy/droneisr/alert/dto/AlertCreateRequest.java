package com.ssafy.droneisr.alert.dto;

import java.time.OffsetDateTime;
import java.util.List;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * POST /api/alerts 요청 본문 (docs specs/04-api.md 2절). 검증 규칙은 AI 목 서버(scripts/mock_backend.py)와 같다.
 * detectedAt을 OffsetDateTime으로 받으므로 오프셋이 없는 시간("2026-12-07T15:05:12")은 읽는 단계에서 400이 된다.
 */
public record AlertCreateRequest(
        @NotBlank String droneId,
        @NotNull Integer trackId,
        @NotBlank String className,
        @NotNull @DecimalMin("0.0") @DecimalMax("1.0") Double confidence,
        @NotNull @Size(min = 4, max = 4) List<@NotNull Integer> bbox,
        @NotNull @PositiveOrZero Integer frameId,
        @NotNull OffsetDateTime detectedAt
) {

    /** bbox [x, y, w, h]의 너비와 높이는 0보다 커야 한다. 개수 검사는 @Size가 맡는다. */
    @AssertTrue(message = "bbox의 w, h는 0보다 커야 한다")
    public boolean isBboxSizePositive() {
        if (bbox == null || bbox.size() != 4 || bbox.get(2) == null || bbox.get(3) == null) {
            return true;
        }
        return bbox.get(2) > 0 && bbox.get(3) > 0;
    }

    public int[] bboxArray() {
        return bbox.stream().mapToInt(Integer::intValue).toArray();
    }
}
