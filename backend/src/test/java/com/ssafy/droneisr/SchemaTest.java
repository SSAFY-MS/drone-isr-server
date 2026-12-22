package com.ssafy.droneisr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;

import com.ssafy.droneisr.alert.domain.Alert;
import com.ssafy.droneisr.alert.repository.AlertRepository;
import com.ssafy.droneisr.drone.domain.Drone;
import com.ssafy.droneisr.drone.domain.LinkState;
import com.ssafy.droneisr.drone.repository.DroneRepository;
import com.ssafy.droneisr.report.domain.SituationReport;
import com.ssafy.droneisr.report.repository.SituationReportRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/** B01 완료 조건: 스키마(mybatis: db/schema-*.sql, jpa: 엔티티)가 만들어지고, 시드와 제약(docs 05-db.md)이 동작한다. */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SchemaTest {

    private static final Instant T0 = Instant.parse("2026-12-07T06:05:12.120Z");

    @Autowired DroneRepository droneRepository;
    @Autowired AlertRepository alertRepository;
    @Autowired SituationReportRepository reportRepository;

    @Test
    void 기동하면_UAV_01이_CONNECTED로_등록된다() {
        Drone drone = droneRepository.findById("UAV-01").orElseThrow();
        assertThat(drone.getLinkState()).isEqualTo(LinkState.CONNECTED);
    }

    @Test
    void 멱등_키가_같은_경보는_DB가_거부한다() {
        Drone drone = droneRepository.findById("UAV-01").orElseThrow();
        alertRepository.insert(alert(drone, 7, 142));

        assertThat(alertRepository.existsByIdempotencyKey("UAV-01", 7, 142)).isTrue();
        assertThatThrownBy(() -> alertRepository.insert(alert(drone, 7, 142)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 프레임이_다르면_같은_trackId도_저장된다() {
        Drone drone = droneRepository.findById("UAV-01").orElseThrow();
        alertRepository.insert(alert(drone, 7, 142));
        alertRepository.insert(alert(drone, 7, 143));

        assertThat(alertRepository.count()).isEqualTo(2);
    }

    @Test
    void 경보당_보고서는_1건만_저장된다() {
        Alert saved = alert(droneRepository.findById("UAV-01").orElseThrow(), 7, 142);
        alertRepository.insert(saved);
        reportRepository.insert(SituationReport.pending(saved, T0));

        assertThat(reportRepository.findByAlertId(saved.getId())).isPresent();
        assertThatThrownBy(() -> reportRepository.insert(SituationReport.pending(saved, T0)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void 시간과_bbox가_그대로_저장되고_읽힌다() {
        Alert saved = alert(droneRepository.findById("UAV-01").orElseThrow(), 7, 142);
        alertRepository.insert(saved);
        Alert found = alertRepository.findById(saved.getId()).orElseThrow();

        assertThat(found.getDetectedAt()).isEqualTo(T0);
        assertThat(found.getBbox()).isEqualTo("412,220,64,38");
        assertThat(found.bboxArray()).containsExactly(412, 220, 64, 38);
    }

    private static Alert alert(Drone drone, int trackId, int frameId) {
        return Alert.create(drone, trackId, frameId, "car", 0.91, new int[]{412, 220, 64, 38},
                T0, T0.plusMillis(180), Duration.ofSeconds(5));
    }
}
