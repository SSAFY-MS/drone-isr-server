package com.ssafy.droneisr.report.service;

import java.util.List;
import java.util.Optional;

import com.ssafy.droneisr.common.time.Times;
import com.ssafy.droneisr.config.IsrProperties;
import com.ssafy.droneisr.report.client.ReportRequest;
import com.ssafy.droneisr.report.domain.ReportStatus;
import com.ssafy.droneisr.report.domain.SituationReport;
import com.ssafy.droneisr.report.event.ReportCompletedEvent;
import com.ssafy.droneisr.report.repository.SituationReportRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 보고 연동의 DB 읽기와 쓰기만 맡는다. 문장 생성(Ollama 호출)은 ReportService가 트랜잭션 밖에서 한다
 * (최대 15초 동안 DB 연결과 행을 붙잡지 않기 위해서다). 다른 빈에 둔 이유는 LinkRecorder와 같다:
 * 같은 클래스에서 부르면 프록시를 거치지 않아 @Transactional이 걸리지 않는다.
 */
@Component
@RequiredArgsConstructor
public class ReportRecorder {

    private final SituationReportRepository reportRepository;
    private final ApplicationEventPublisher events;
    private final IsrProperties props;

    // 그 드론의 PENDING 보고서를 모두 모은다. 없으면 빈 값(그 드론은 건너뛴다)
    @Transactional(readOnly = true)
    public Optional<ReportBatch> collect(String droneId) {
        List<SituationReport> pending = reportRepository.findWithAlertByDroneAndStatus(droneId, ReportStatus.PENDING);
        if (pending.isEmpty()) {
            return Optional.empty();
        }
        // 이미 탐지 시각 최신순이다. 문장 생성에는 최신 최대 50건만 쓰고, 문장은 모은 보고서 전부에 저장한다(07 #18, #24)
        List<ReportRequest.Item> items = pending.stream()
                .limit(props.reportMaxAlerts())
                .map(r -> new ReportRequest.Item(r.getAlert().getTrackId(), r.getAlert().getClassName(),
                        r.getAlert().getConfidence(), Times.kst(r.getAlert().getDetectedAt())))
                .toList();
        List<Long> reportIds = pending.stream().map(SituationReport::getId).toList();
        return Optional.of(new ReportBatch(droneId, reportIds, new ReportRequest(droneId, items)));
    }

    @Transactional
    public void complete(ReportBatch batch, String summary, int latencyMs) {
        List<SituationReport> reports = stillPending(batch);
        reports.forEach(r -> {
            r.done(summary, latencyMs);
            reportRepository.update(r);
        });
        publish(batch.droneId(), reports, summary, ReportStatus.DONE);
    }

    // 실패하면 모은 보고서 전부를 FAILED로 두고 다시 요청하지 않는다(04-api 3절)
    @Transactional
    public void fail(ReportBatch batch) {
        List<SituationReport> reports = stillPending(batch);
        reports.forEach(r -> {
            r.fail();
            reportRepository.update(r);
        });
        publish(batch.droneId(), reports, null, ReportStatus.FAILED);
    }

    // 호출하는 동안 상태가 바뀐 보고서는 건드리지 않는다(지금은 바꾸는 곳이 없지만 덮어쓰지 않도록)
    private List<SituationReport> stillPending(ReportBatch batch) {
        return reportRepository.findByIdIn(batch.reportIds()).stream()
                .filter(r -> r.getStatus() == ReportStatus.PENDING)
                .toList();
    }

    private void publish(String droneId, List<SituationReport> reports, String summary, ReportStatus status) {
        if (reports.isEmpty()) {
            return;
        }
        List<Long> alertIds = reports.stream().map(r -> r.getAlert().getId()).toList();
        events.publishEvent(new ReportCompletedEvent(droneId, alertIds, summary, status));
    }
}
