package com.ssafy.droneisr.alert.controller;

import java.time.OffsetDateTime;

import com.ssafy.droneisr.alert.domain.AlertStatus;
import com.ssafy.droneisr.alert.dto.AlertDetailResponse;
import com.ssafy.droneisr.alert.dto.AlertSearchCondition;
import com.ssafy.droneisr.alert.dto.AlertSummaryResponse;
import com.ssafy.droneisr.alert.service.AlertQueryService;
import com.ssafy.droneisr.common.dto.PageResponse;

import lombok.RequiredArgsConstructor;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 대시보드의 경보 조회 입구. 경로는 접수와 같은 /api/alerts이고 GET만 받는다. */
@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
public class AlertQueryController {

    private final AlertQueryService alertQueryService;

    /** 경보 이력. 모든 필터는 선택이다. */
    @GetMapping
    public PageResponse<AlertSummaryResponse> search(
            @RequestParam(required = false) String droneId,
            @RequestParam(required = false) AlertStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return alertQueryService.search(new AlertSearchCondition(droneId, status, from, to), page, size);
    }

    /** 경보 상세(보고서, 대응 이력 포함). 없으면 404 ALERT_NOT_FOUND. */
    @GetMapping("/{id}")
    public AlertDetailResponse detail(@PathVariable Long id) {
        return alertQueryService.getDetail(id);
    }
}
