package com.ssafy.droneisr.alert.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import com.ssafy.droneisr.alert.domain.Alert;
import com.ssafy.droneisr.alert.domain.AlertStatus;
import com.ssafy.droneisr.alert.repository.AlertRepository;
import com.ssafy.droneisr.report.domain.ReportStatus;
import com.ssafy.droneisr.report.repository.SituationReportRepository;
import com.ssafy.droneisr.support.AlertApiTestSupport;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** POST /api/alerts: B02·B07 완료 조건 (docs 01-requirements.md F2, F3, F8). */
class AlertReceiveApiTest extends AlertApiTestSupport {

    @Autowired AlertRepository alertRepository;
    @Autowired SituationReportRepository reportRepository;

    @Test
    void 신규_경보는_201로_저장되고_보고서가_PENDING으로_생긴다() throws Exception {
        postAlert(7, 142, now).andExpect(status().isCreated());

        assertThat(alertRepository.count()).isEqualTo(1);
        Alert saved = alertRepository.findAll().get(0);
        assertThat(saved.getStatus()).isEqualTo(AlertStatus.NEW);
        assertThat(reportRepository.findByAlert_Id(saved.getId()).orElseThrow().getStatus())
                .isEqualTo(ReportStatus.PENDING);
    }

    @Test
    void 같은_trackId를_100번_보내면_저장은_1건이다() throws Exception {
        postAlert(7, 0, now).andExpect(status().isCreated());
        for (int frame = 1; frame < 100; frame++) {
            clock.advance(Duration.ofMillis(100));
            postAlert(7, frame, clock.instant()).andExpect(status().isOk());
        }
        assertThat(alertRepository.count()).isEqualTo(1);
    }

    @Test
    void 같은_요청을_3번_보내면_저장은_1건이다() throws Exception {
        postAlert(7, 142, now).andExpect(status().isCreated());
        postAlert(7, 142, now).andExpect(status().isOk());
        postAlert(7, 142, now).andExpect(status().isOk());

        assertThat(alertRepository.count()).isEqualTo(1);
    }

    @Test
    void 재전송이_30초_뒤에_와도_저장하지_않는다() throws Exception {
        postAlert(7, 142, now).andExpect(status().isCreated());
        clock.advance(Duration.ofSeconds(31));

        postAlert(7, 142, now).andExpect(status().isOk()); // 같은 frameId: 멱등 키가 막는다
        assertThat(alertRepository.count()).isEqualTo(1);
    }

    @Test
    void 중복_방지_30초가_지나면_같은_trackId도_새로_저장한다() throws Exception {
        postAlert(7, 142, now).andExpect(status().isCreated());
        clock.advance(Duration.ofSeconds(30));

        postAlert(7, 450, clock.instant()).andExpect(status().isCreated());
        assertThat(alertRepository.count()).isEqualTo(2);
    }

    @Test
    void 탐지보다_8초_늦게_받은_경보는_지연으로_저장된다() throws Exception {
        postAlert(7, 142, now.minusSeconds(8)).andExpect(status().isCreated());
        postAlert(8, 143, now.minusSeconds(5)).andExpect(status().isCreated());

        assertThat(alertRepository.findAll())
                .extracting(Alert::getTrackId, Alert::isDelayed)
                .containsExactlyInAnyOrder(tuple(7, true), tuple(8, false));
    }

    @Test
    void 형식이_틀리면_400_VALIDATION_FAILED다() throws Exception {
        String ok = "\"droneId\":\"UAV-01\",\"trackId\":7,\"className\":\"car\",\"confidence\":0.91,\"frameId\":142";
        String time = "\"detectedAt\":\"" + kst(now) + "\"";

        // bbox가 3개
        postRaw("{" + ok + ",\"bbox\":[1,2,3]," + time + "}").andExpect(badRequest());
        // w가 0
        postRaw("{" + ok + ",\"bbox\":[1,2,0,4]," + time + "}").andExpect(badRequest());
        // 시간에 오프셋이 없음
        postRaw("{" + ok + ",\"bbox\":[1,2,3,4],\"detectedAt\":\"2026-12-07T15:05:12\"}").andExpect(badRequest());
        // confidence가 1을 넘음
        postRaw("{" + ok.replace("0.91", "1.5") + ",\"bbox\":[1,2,3,4]," + time + "}").andExpect(badRequest());
        // frameId 누락
        postRaw("{" + ok.replace(",\"frameId\":142", "") + ",\"bbox\":[1,2,3,4]," + time + "}").andExpect(badRequest());

        assertThat(alertRepository.count()).isZero();
    }

    @Test
    void 없는_드론이면_404_DRONE_NOT_FOUND다() throws Exception {
        postRaw(body("UAV-99", 7, 142, now))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DRONE_NOT_FOUND"));
    }
}
