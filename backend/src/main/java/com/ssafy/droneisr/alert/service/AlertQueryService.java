package com.ssafy.droneisr.alert.service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import com.ssafy.droneisr.alert.domain.Alert;
import com.ssafy.droneisr.alert.dto.AlertDetailResponse;
import com.ssafy.droneisr.alert.dto.AlertSearchCondition;
import com.ssafy.droneisr.alert.dto.AlertSummaryResponse;
import com.ssafy.droneisr.alert.repository.AlertActionRepository;
import com.ssafy.droneisr.alert.repository.AlertRepository;
import com.ssafy.droneisr.alert.repository.AlertSpecifications;
import com.ssafy.droneisr.common.dto.PageResponse;
import com.ssafy.droneisr.common.error.BusinessException;
import com.ssafy.droneisr.common.error.ErrorCode;
import com.ssafy.droneisr.report.domain.ReportStatus;
import com.ssafy.droneisr.report.domain.SituationReport;
import com.ssafy.droneisr.report.repository.SituationReportRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 경보 조회(읽기)만 맡는다. 읽기 전용 트랜잭션이라 변경 감지 비용이 없다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AlertQueryService {

    private static final int MAX_PAGE_SIZE = 100;

    private final AlertRepository alertRepository;
    private final AlertActionRepository actionRepository;
    private final SituationReportRepository reportRepository;

    /** 경보 이력: 필터 + 페이지, 탐지 시각 최신순. */
    public PageResponse<AlertSummaryResponse> search(AlertSearchCondition cond, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "detectedAt").and(Sort.by(Sort.Direction.DESC, "id")));
        Page<Alert> alerts = alertRepository.findAll(AlertSpecifications.matches(cond), pageable);

        // 경보마다 보고서를 따로 조회하지 않고(N+1) 한 번에 가져와 맞춘다
        List<Long> ids = alerts.getContent().stream().map(Alert::getId).toList();
        Map<Long, ReportStatus> reportStatus = ids.isEmpty() ? Map.of()
                : reportRepository.findByAlert_IdIn(ids).stream()
                        .collect(Collectors.toMap(r -> r.getAlert().getId(), SituationReport::getStatus));

        return PageResponse.of(alerts, a -> AlertSummaryResponse.of(a, reportStatus.get(a.getId())));
    }

    /** 경보 상세: 경보 + 보고서 + 대응 이력(시간순). */
    public AlertDetailResponse getDetail(Long alertId) {
        Alert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ALERT_NOT_FOUND, "없는 경보다: " + alertId));
        SituationReport report = reportRepository.findByAlert_Id(alertId).orElse(null);
        return AlertDetailResponse.of(alert, report, actionRepository.findByAlert_IdOrderByActedAtAsc(alertId));
    }
}
