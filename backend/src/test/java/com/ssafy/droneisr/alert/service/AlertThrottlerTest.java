package com.ssafy.droneisr.alert.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import com.ssafy.droneisr.config.IsrProperties;
import com.ssafy.droneisr.support.MutableClock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AlertThrottlerTest {

    private static final Instant T0 = Instant.parse("2026-12-07T06:05:12Z");

    private MutableClock clock;
    private AlertThrottler throttler;

    @BeforeEach
    void setUp() {
        clock = new MutableClock(T0);
        IsrProperties props = new IsrProperties(Duration.ofSeconds(3), Duration.ofSeconds(30), Duration.ofSeconds(5),
                Duration.ofSeconds(15), Duration.ofSeconds(10), 50, "http://localhost:11434", "qwen3:4b", 4, List.of());
        throttler = new AlertThrottler(props, clock);
    }

    @Test
    void 같은_표적을_100번_보내면_1번만_통과한다() {
        long accepted = IntStream.range(0, 100)
                .filter(i -> throttler.shouldAccept("UAV-01", 7, T0.plusMillis(i * 100L)))
                .count();
        assertThat(accepted).isEqualTo(1);
    }

    @Test
    void 동시에_100번_보내도_1번만_통과한다() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(16);
        try {
            List<Callable<Boolean>> calls = IntStream.range(0, 100)
                    .<Callable<Boolean>>mapToObj(i -> () -> throttler.shouldAccept("UAV-01", 7, T0))
                    .toList();
            long accepted = 0;
            for (Future<Boolean> f : pool.invokeAll(calls)) {
                if (f.get()) accepted++;
            }
            assertThat(accepted).isEqualTo(1);
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    void 정확히_30초가_지나면_다시_통과한다() {
        assertThat(throttler.shouldAccept("UAV-01", 7, T0)).isTrue();
        assertThat(throttler.shouldAccept("UAV-01", 7, T0.plusMillis(29_999))).isFalse();
        assertThat(throttler.shouldAccept("UAV-01", 7, T0.plusSeconds(30))).isTrue();
    }

    @Test
    void trackId나_드론이_다르면_따로_판단한다() {
        assertThat(throttler.shouldAccept("UAV-01", 7, T0)).isTrue();
        assertThat(throttler.shouldAccept("UAV-01", 8, T0)).isTrue();
        assertThat(throttler.shouldAccept("UAV-02", 7, T0)).isTrue();
    }

    @Test
    void 저장이_실패해_취소하면_재전송이_통과한다() {
        assertThat(throttler.shouldAccept("UAV-01", 7, T0)).isTrue();
        throttler.cancel("UAV-01", 7, T0);
        assertThat(throttler.shouldAccept("UAV-01", 7, T0.plusMillis(500))).isTrue();
    }

    @Test
    void 취소는_그_사이_새로_기록된_시각을_지우지_않는다() {
        throttler.shouldAccept("UAV-01", 7, T0);
        throttler.cancel("UAV-01", 7, T0.minusSeconds(1)); // 다른 시각의 취소 요청
        assertThat(throttler.shouldAccept("UAV-01", 7, T0.plusSeconds(1))).isFalse();
    }

    @Test
    void 기한이_지난_키는_정리된다() {
        throttler.shouldAccept("UAV-01", 7, T0);
        throttler.shouldAccept("UAV-01", 8, T0.plusSeconds(20));

        clock.set(T0.plusSeconds(30));
        throttler.evictExpired();

        assertThat(throttler.size()).isEqualTo(1);
    }
}
