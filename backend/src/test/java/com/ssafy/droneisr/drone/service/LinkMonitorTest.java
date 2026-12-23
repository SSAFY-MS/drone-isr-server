package com.ssafy.droneisr.drone.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import com.ssafy.droneisr.common.error.BusinessException;
import com.ssafy.droneisr.common.error.ErrorCode;
import com.ssafy.droneisr.config.IsrProperties;
import com.ssafy.droneisr.drone.domain.Drone;
import com.ssafy.droneisr.drone.domain.LinkEventType;
import com.ssafy.droneisr.drone.repository.DroneRepository;
import com.ssafy.droneisr.support.MutableClock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * LinkMonitor의 판단만 검사한다. 스프링과 DB 없이 LinkRecorder와 DroneRepository를 가짜(mock)로 바꾸고,
 * "DB에 이렇게 기록하라고 불렀나"를 verify로 확인한다. 시간은 MutableClock으로 움직인다.
 */
class LinkMonitorTest {

    private static final Instant T0 = Instant.parse("2026-12-07T06:05:12Z");
    private static final String UAV = "UAV-01";

    private MutableClock clock;
    private LinkRecorder recorder;
    private DroneRepository droneRepository;
    private LinkMonitor monitor;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(T0);
        recorder = mock(LinkRecorder.class);              // 아무 일도 안 하고, 불린 기록만 남긴다
        droneRepository = mock(DroneRepository.class);
        when(droneRepository.findAllByOrderByDroneIdAsc()).thenReturn(List.of(Drone.seed(UAV, java.time.Instant.EPOCH)));   // CONNECTED 드론 1대

        IsrProperties props = new IsrProperties(Duration.ofSeconds(3), Duration.ofSeconds(30), Duration.ofSeconds(5),
                Duration.ofSeconds(15), Duration.ofSeconds(10), 50, "http://localhost:11434", "qwen3:4b", 4, List.of());
        monitor = new LinkMonitor(recorder, droneRepository, props, clock);
        monitor.loadDrones();   // 기동 시각 T0를 lastSeen으로
    }

    // ── 무신호 ─────────────────────────────────────────────

    @Test
    void 신호가_3초_넘게_없으면_LINK_LOST를_1번_기록한다() {
        monitor.onHeartbeat(UAV, true, 14.2);   // T0에 마지막 신호

        clock.advance(Duration.ofMillis(3100));
        monitor.check();

        verify(recorder).record(UAV, LinkEventType.LINK_LOST, T0.plusMillis(3100));
    }

    @Test
    void 정확히_3초면_아직_두절이_아니다() {
        monitor.onHeartbeat(UAV, true, 14.2);

        clock.advance(Duration.ofSeconds(3));
        monitor.check();

        verify(recorder, never()).record(any(), any(), any());
    }

    @Test
    void 기동_후_신호가_한_번도_없으면_3초_뒤_LINK_LOST다() {
        // onHeartbeat 없이: loadDrones()가 lastSeen을 기동 시각으로 둔다
        clock.advance(Duration.ofMillis(3100));
        monitor.check();

        verify(recorder).record(UAV, LinkEventType.LINK_LOST, T0.plusMillis(3100));
    }

    @Test
    void 두절이_이어져도_다시_기록하지_않는다() {
        clock.advance(Duration.ofMillis(3100));
        for (int i = 0; i < 10; i++) {
            monitor.check();
            clock.advance(Duration.ofSeconds(1));
        }

        verify(recorder, times(1)).record(eq(UAV), eq(LinkEventType.LINK_LOST), any());
    }

    // ── 복구 ───────────────────────────────────────────────

    @Test
    void 정상_신호가_다시_오면_RECOVERED를_1번_기록한다() {
        clock.advance(Duration.ofMillis(3100));
        monitor.check();                          // LINK_LOST

        clock.advance(Duration.ofSeconds(1));
        monitor.onHeartbeat(UAV, true, 14.2);     // 복구
        clock.advance(Duration.ofSeconds(1));
        monitor.onHeartbeat(UAV, true, 14.2);     // 이미 CONNECTED: 다시 기록하지 않는다

        verify(recorder, times(1)).record(UAV, LinkEventType.RECOVERED, T0.plusMillis(4100));
    }

    @Test
    void 복구된_뒤_다시_끊기면_LINK_LOST를_또_기록한다() {
        clock.advance(Duration.ofMillis(3100));
        monitor.check();                          // LINK_LOST 1번째
        monitor.onHeartbeat(UAV, true, 14.2);     // RECOVERED

        clock.advance(Duration.ofMillis(3100));
        monitor.check();                          // LINK_LOST 2번째

        verify(recorder, times(2)).record(eq(UAV), eq(LinkEventType.LINK_LOST), any());
    }

    @Test
    void 두절_중에_streamOk_false_신호는_복구가_아니다() {
        clock.advance(Duration.ofMillis(3100));
        monitor.check();                          // LINK_LOST

        monitor.onHeartbeat(UAV, false, 0.0);     // 신호는 왔지만 영상이 여전히 끊김

        verify(recorder, never()).record(any(), eq(LinkEventType.RECOVERED), any());
    }

    // ── 영상 끊김(streamOk=false) ───────────────────────────

    @Test
    void streamOk_false가_3초_넘게_이어지면_LINK_LOST다() {
        for (int i = 0; i < 4; i++) {             // T0+1 ~ T0+4초: 신호는 오지만 영상이 끊김
            clock.advance(Duration.ofSeconds(1));
            monitor.onHeartbeat(UAV, false, 0.0);
        }
        clock.advance(Duration.ofMillis(500));    // T0+4.5: 끊김 시작(T0+1)부터 3.5초, 마지막 신호부터 0.5초
        monitor.check();

        // 신호는 0.5초 전에 왔으므로 무신호가 아니라 영상 끊김으로 두절된 것이다
        verify(recorder).record(UAV, LinkEventType.LINK_LOST, T0.plusMillis(4500));
    }

    @Test
    void streamOk가_중간에_true가_되면_처음부터_다시_센다() {
        clock.advance(Duration.ofSeconds(1));
        monitor.onHeartbeat(UAV, false, 0.0);     // T0+1 끊김 시작
        clock.advance(Duration.ofSeconds(1));
        monitor.onHeartbeat(UAV, false, 0.0);
        clock.advance(Duration.ofSeconds(1));
        monitor.onHeartbeat(UAV, true, 14.2);     // T0+3 회복: 세던 것을 지운다
        clock.advance(Duration.ofSeconds(1));
        monitor.onHeartbeat(UAV, false, 0.0);     // T0+4 다시 끊김 시작
        clock.advance(Duration.ofSeconds(1));
        monitor.onHeartbeat(UAV, false, 0.0);
        clock.advance(Duration.ofSeconds(1));
        monitor.onHeartbeat(UAV, false, 0.0);     // T0+6

        monitor.check();   // 처음(T0+1)부터면 5초지만, 다시 센 것(T0+4)부터는 2초

        verify(recorder, never()).record(any(), any(), any());
    }

    // ── 실패와 예외 ─────────────────────────────────────────

    @Test
    void 기록이_실패하면_다음_검사에서_다시_시도한다() {
        doThrow(new RuntimeException("DB 오류"))  // 1번째 호출은 실패
                .doNothing()                       // 2번째부터 성공
                .when(recorder).record(eq(UAV), eq(LinkEventType.LINK_LOST), any());

        clock.advance(Duration.ofMillis(3100));
        monitor.check();                           // 실패: 메모리는 CONNECTED로 남아야 한다
        clock.advance(Duration.ofSeconds(1));
        monitor.check();                           // 다시 시도해서 성공
        clock.advance(Duration.ofSeconds(1));
        monitor.check();                           // 이제 LINK_LOST라 더 부르지 않는다

        verify(recorder, times(2)).record(eq(UAV), eq(LinkEventType.LINK_LOST), any());
    }

    @Test
    void 한_드론의_기록_실패가_다른_드론_검사를_막지_않는다() {
        when(droneRepository.findAllByOrderByDroneIdAsc()).thenReturn(List.of(Drone.seed("UAV-01", java.time.Instant.EPOCH),
                Drone.seed("UAV-02", java.time.Instant.EPOCH)));
        monitor.loadDrones();
        doThrow(new BusinessException(ErrorCode.DRONE_NOT_FOUND))   // UAV-01은 계속 실패
                .when(recorder).record(eq("UAV-01"), any(), any());

        clock.advance(Duration.ofMillis(3100));
        monitor.check();

        verify(recorder).record(eq("UAV-02"), eq(LinkEventType.LINK_LOST), any());
    }

    @Test
    void 없는_드론의_신호는_404이고_메모리에_남지_않는다() {
        doThrow(new BusinessException(ErrorCode.DRONE_NOT_FOUND))
                .when(recorder).touch(eq("UAV-99"), any());

        assertThatThrownBy(() -> monitor.onHeartbeat("UAV-99", true, 14.2))
                .isInstanceOf(BusinessException.class);

        assertThat(monitor.fpsOf("UAV-99")).isNull();
    }

    // ── fps ────────────────────────────────────────────────

    @Test
    void fps는_신호_전에는_null이고_신호_후에는_마지막_값이다() {
        assertThat(monitor.fpsOf(UAV)).isNull();

        monitor.onHeartbeat(UAV, true, 14.2);
        monitor.onHeartbeat(UAV, true, 13.8);

        assertThat(monitor.fpsOf(UAV)).isEqualTo(13.8);
    }

    @Test
    void 신호마다_DB의_마지막_수신_시각을_갱신한다() {
        monitor.onHeartbeat(UAV, true, 14.2);
        clock.advance(Duration.ofSeconds(1));
        monitor.onHeartbeat(UAV, true, 14.2);

        verify(recorder).touch(UAV, T0);
        verify(recorder).touch(UAV, T0.plusSeconds(1));
    }
}
