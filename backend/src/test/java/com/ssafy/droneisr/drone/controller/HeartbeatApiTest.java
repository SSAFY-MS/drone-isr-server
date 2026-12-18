package com.ssafy.droneisr.drone.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;

import com.jayway.jsonpath.JsonPath;

import com.ssafy.droneisr.drone.domain.LinkEvent;
import com.ssafy.droneisr.drone.domain.LinkEventType;
import com.ssafy.droneisr.drone.domain.LinkState;
import com.ssafy.droneisr.drone.event.LinkStateChangedEvent;
import com.ssafy.droneisr.drone.repository.DroneRepository;
import com.ssafy.droneisr.drone.repository.LinkEventRepository;
import com.ssafy.droneisr.drone.service.LinkMonitor;
import com.ssafy.droneisr.support.AlertApiTestSupport;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.ResultActions;

/**
 * POST /api/heartbeat, GET /api/drones/status: B03 완료 조건 (docs 01-requirements.md F4).
 * 스프링 전체 + H2로 "신호 → 메모리 판단 → DB 기록 → 조회"가 실제로 이어지는지 본다.
 * 1초 검사는 테스트에서 꺼져 있으므로(isr.scheduling-enabled=false) check()를 직접 부른다.
 */
@RecordApplicationEvents   // 테스트 동안 발행된 이벤트를 모아 둔다
class HeartbeatApiTest extends AlertApiTestSupport {

    private static final String UAV = "UAV-01";

    @Autowired LinkMonitor linkMonitor;
    @Autowired DroneRepository droneRepository;
    @Autowired LinkEventRepository linkEventRepository;
    @Autowired ApplicationEvents events;

    @BeforeEach
    void resetMonitor() {
        // LinkMonitor는 메모리라 테스트끼리 공유되지만 DB는 테스트마다 롤백된다.
        // 앞 테스트의 LINK_LOST가 메모리에 남지 않도록, 지금 DB 상태(CONNECTED)와 시각으로 다시 읽는다
        linkMonitor.loadDrones();
    }

    // ── POST /api/heartbeat ────────────────────────────────

    @Test
    void 정상_신호는_204이고_마지막_수신_시각과_fps가_상태_조회에_나온다() throws Exception {
        heartbeat(UAV, true, 14.2).andExpect(status().isNoContent());

        String body = mvc.perform(get("/api/drones/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].droneId").value(UAV))
                .andExpect(jsonPath("$[0].name").value(UAV))
                .andExpect(jsonPath("$[0].linkState").value("CONNECTED"))
                .andExpect(jsonPath("$[0].fps").value(14.2))
                .andReturn().getResponse().getContentAsString();

        assertKst(JsonPath.read(body, "$[0].lastSeenAt"), now);   // +09:00으로 나간다
    }

    @Test
    void 형식이_틀린_신호는_400이다() throws Exception {
        postRawHeartbeat("""
                {"droneId":"","streamOk":true,"fps":14.2}
                """).andExpect(badRequest());                                  // droneId 빈 문자열
        postRawHeartbeat("""
                {"droneId":"UAV-01","fps":14.2}
                """).andExpect(badRequest());                                  // streamOk 없음
        postRawHeartbeat("""
                {"droneId":"UAV-01","streamOk":true,"fps":-1}
                """).andExpect(badRequest());                                  // fps 음수
        postRawHeartbeat("""
                {"droneId":"UAV-01","streamOk":true,"sentAt":"2026-12-07T15:05:12"}
                """).andExpect(badRequest());                                  // 오프셋 없는 시각
    }

    @Test
    void fps와_sentAt이_없어도_신호는_받는다() throws Exception {
        postRawHeartbeat("""
                {"droneId":"UAV-01","streamOk":true}
                """).andExpect(status().isNoContent());
    }

    @Test
    void 없는_드론의_신호는_404다() throws Exception {
        heartbeat("UAV-99", true, 14.2)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DRONE_NOT_FOUND"));
    }

    // ── 두절과 복구: 신호 → 판단 → DB → 이벤트 → 조회 ──────────────

    @Test
    void 신호가_3초_넘게_끊기면_LINK_LOST_다시_오면_RECOVERED가_1번씩_기록된다() throws Exception {
        heartbeat(UAV, true, 14.2).andExpect(status().isNoContent());

        // 3.1초 동안 신호 없음 → 검사 3번 해도 기록은 1번
        clock.advance(Duration.ofMillis(3100));
        linkMonitor.check();
        linkMonitor.check();
        linkMonitor.check();

        assertThat(droneRepository.findById(UAV).orElseThrow().getLinkState()).isEqualTo(LinkState.LINK_LOST);
        mvc.perform(get("/api/drones/status")).andExpect(jsonPath("$[0].linkState").value("LINK_LOST"));

        // 신호 재개 → 2번 와도 복구 기록은 1번
        clock.advance(Duration.ofSeconds(1));
        heartbeat(UAV, true, 14.2).andExpect(status().isNoContent());
        heartbeat(UAV, true, 14.2).andExpect(status().isNoContent());

        assertThat(droneRepository.findById(UAV).orElseThrow().getLinkState()).isEqualTo(LinkState.CONNECTED);
        assertThat(linkEventRepository.findByDrone_DroneIdOrderByChangedAtAsc(UAV))
                .extracting(LinkEvent::getState)
                .containsExactly(LinkEventType.LINK_LOST, LinkEventType.RECOVERED);
        // B04가 받아 푸시할 이벤트도 전이마다 1번씩 나갔다
        assertThat(events.stream(LinkStateChangedEvent.class))
                .extracting(LinkStateChangedEvent::type)
                .containsExactly(LinkEventType.LINK_LOST, LinkEventType.RECOVERED);
    }

    // ── GET /api/drones/status ─────────────────────────────

    @Test
    void 신호를_받기_전에는_마지막_수신_시각과_fps가_null이다() throws Exception {
        mvc.perform(get("/api/drones/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].droneId").value(UAV))
                .andExpect(jsonPath("$[0].linkState").value("CONNECTED"))
                .andExpect(jsonPath("$[0].lastSeenAt").doesNotExist())
                .andExpect(jsonPath("$[0].fps").doesNotExist());
    }

    // ── 보조 ───────────────────────────────────────────────

    private ResultActions heartbeat(String droneId, boolean streamOk, double fps) throws Exception {
        return postRawHeartbeat("""
                {"droneId":"%s","streamOk":%s,"fps":%s,"sentAt":"%s"}
                """.formatted(droneId, streamOk, fps, kst(clock.instant())));
    }

    private ResultActions postRawHeartbeat(String json) throws Exception {
        return mvc.perform(post("/api/heartbeat").contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
