package com.ssafy.droneisr.alert.service;

import java.time.Clock;
import java.time.Instant;

import com.ssafy.droneisr.alert.domain.Alert;
import com.ssafy.droneisr.alert.dto.AlertCreateRequest;
import com.ssafy.droneisr.alert.event.AlertSavedEvent;
import com.ssafy.droneisr.alert.repository.AlertRepository;
import com.ssafy.droneisr.common.error.BusinessException;
import com.ssafy.droneisr.common.error.ErrorCode;
import com.ssafy.droneisr.config.IsrProperties;
import com.ssafy.droneisr.drone.domain.Drone;
import com.ssafy.droneisr.drone.repository.DroneRepository;
import com.ssafy.droneisr.report.domain.SituationReport;
import com.ssafy.droneisr.report.repository.SituationReportRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 경보 접수(쓰기)를 맡는다. 대응(승인, 무시)은 {@link AlertActionService}가 맡는다.
 * 조회(읽기)는 {@link AlertQueryService}가 맡는다.
 */
@Service
@RequiredArgsConstructor
public class AlertService {

    private final AlertRepository alertRepository;
    private final SituationReportRepository reportRepository;
    private final DroneRepository droneRepository;
    private final AlertThrottler throttler;
    private final ApplicationEventPublisher events;
    private final IsrProperties properties;
    private final Clock clock;

    /**
     * 경보 접수 (F2, F3, F8). 순서가 중요하다.
     * 1. 드론 확인 → 2. 재전송 확인(멱등 키) → 3. 30초 중복 확인 → 4. 저장 → 5. 이벤트 발행
     * 재전송 확인을 스로틀러보다 먼저 하는 이유: 스로틀러는 시각을 기록하는 부수효과가 있다.
     */
    @Transactional
    public ReceiveResult receive(AlertCreateRequest req) {
        Instant now = Instant.now(clock);

        Drone drone = droneRepository.findById(req.droneId())
                .orElseThrow(() -> new BusinessException(ErrorCode.DRONE_NOT_FOUND, "없는 드론이다: " + req.droneId()));

        if (alertRepository.existsByIdempotencyKey(req.droneId(), req.trackId(), req.frameId())) {
            return ReceiveResult.duplicate();
        }
        if (!throttler.shouldAccept(req.droneId(), req.trackId(), now)) {
            return ReceiveResult.throttled();
        }
        cancelThrottleOnRollback(req.droneId(), req.trackId(), now);

        Alert alert = Alert.create(drone, req.trackId(), req.frameId(), req.className(),
                req.confidence(), req.bboxArray(), req.detectedAt().toInstant(), now,
                properties.delayedThreshold());
        alertRepository.insert(alert);   // id가 채워진다
        reportRepository.insert(SituationReport.pending(alert, now));

        events.publishEvent(new AlertSavedEvent(alert.getId(), req.droneId()));
        return ReceiveResult.created(alert.getId());
    }

    /** 트랜잭션이 커밋되지 않고 끝나면 스로틀러 기록을 되돌린다. AI 서버의 재전송이 다시 저장될 수 있게 하기 위해서다. */
    private void cancelThrottleOnRollback(String droneId, int trackId, Instant acceptedAt) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    throttler.cancel(droneId, trackId, acceptedAt);
                }
            }
        });
    }
}
