package com.ssafy.droneisr.report.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.ssafy.droneisr.drone.domain.Drone;
import com.ssafy.droneisr.drone.repository.DroneRepository;
import com.ssafy.droneisr.report.client.ReportClient;
import com.ssafy.droneisr.report.client.ReportFailedException;
import com.ssafy.droneisr.report.client.ReportResponse;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * 상황 보고 연동(B06, docs specs/04-api.md 3절, 07-spec-review 17번).
 * 드론 전체에 타이머 하나를 두고 드론을 차례로 돈다. 앞 드론의 문장을 받은 뒤 다음 드론을 요청하므로
 * Ollama에는 언제나 요청이 1건만 간다(07-spec-review 27번: AI 서버를 거치지 않고 Spring이 직접 부른다).
 * fixedDelay라 한 바퀴가 끝난 뒤 10초를 쉬고, 호출이 겹치지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReportService {

    private final DroneRepository droneRepository;
    private final ReportRecorder recorder;
    private final ReportClient reportClient;
    private final Clock clock;

    // 테스트에서는 isr.scheduling-enabled=false로 꺼지고, 테스트가 runOnce()를 직접 부른다(SchedulingConfig)
    @Scheduled(fixedDelayString = "${isr.report-interval}", initialDelayString = "${isr.report-interval}")
    public void runOnce() {
        List<String> droneIds = droneRepository.findAll(Sort.by("droneId")).stream().map(Drone::getDroneId).toList();
        for (String droneId : droneIds) {
            try {
                reportFor(droneId);
            } catch (RuntimeException e) {
                // 한 드론의 실패(DB 오류 등)가 다른 드론과 다음 바퀴를 막지 않게 한다
                log.warn("보고 처리 실패: droneId={}", droneId, e);
            }
        }
    }

    // 한 드론: PENDING 모으기(트랜잭션) → 문장 생성(트랜잭션 밖) → 결과 저장과 푸시(트랜잭션)
    void reportFor(String droneId) {
        ReportBatch batch = recorder.collect(droneId).orElse(null);
        if (batch == null) {
            return;   // PENDING 보고서가 없는 드론은 건너뛴다
        }
        Instant started = clock.instant();
        ReportResponse response;
        try {
            response = reportClient.requestReport(batch.request());
        } catch (ReportFailedException e) {
            log.warn("보고 실패: droneId={}, 보고서 {}건 FAILED. {}", droneId, batch.reportIds().size(), e.getMessage());
            recorder.fail(batch);
            return;
        }
        int latencyMs = response.latencyMs() != null
                ? response.latencyMs()
                : (int) Duration.between(started, clock.instant()).toMillis();
        recorder.complete(batch, response.summary(), latencyMs);
    }
}
