package com.ssafy.droneisr.alert.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.ssafy.droneisr.config.IsrProperties;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 같은 droneId + trackId의 경보를 일정 시간(기본 30초) 안에 다시 받지 않게 하는 메모리 필터(F3).
 * DB가 아니라 메모리에 두는 이유: 요청마다 DB를 조회하지 않고, 서버를 재시작하면 초기화돼도 문제가 없다.
 */
@Component
public class AlertThrottler {

    private final Map<String, Instant> lastAcceptedAt = new ConcurrentHashMap<>();
    private final Duration window;
    private final Clock clock;

    public AlertThrottler(IsrProperties properties, Clock clock) {
        this.window = properties.throttleWindow();
        this.clock = clock;
    }

    /**
     * 통과시킬지 판단하고, 통과면 그 시각을 기록한다.
     * 판단과 기록을 compute() 안에서 한 번에 해서, 같은 키가 동시에 와도 하나만 통과한다
     * (설계서 7.1 예시처럼 get과 put을 따로 하면 둘 다 통과할 수 있다).
     */
    public boolean shouldAccept(String droneId, int trackId, Instant now) {
        boolean[] accepted = {false};
        lastAcceptedAt.compute(key(droneId, trackId), (k, last) -> {
            if (last != null && Duration.between(last, now).compareTo(window) < 0) {
                return last;
            }
            accepted[0] = true;
            return now;
        });
        return accepted[0];
    }

    /**
     * 통과시켰지만 저장이 실패(롤백)했을 때 기록을 되돌린다.
     * 되돌리지 않으면 AI 서버의 재전송이 "30초 중복"으로 걸러져 경보가 조용히 사라진다.
     * 그 사이 다른 요청이 새 시각을 기록했다면 건드리지 않는다(remove(key, value)).
     */
    public void cancel(String droneId, int trackId, Instant acceptedAt) {
        lastAcceptedAt.remove(key(droneId, trackId), acceptedAt);
    }

    /** 1분마다 기한이 지난 키를 지워 메모리가 계속 늘지 않게 한다. */
    @Scheduled(fixedRate = 60_000)
    public void evictExpired() {
        Instant now = Instant.now(clock);
        lastAcceptedAt.values().removeIf(last -> Duration.between(last, now).compareTo(window) >= 0);
    }

    int size() {
        return lastAcceptedAt.size();
    }

    private static String key(String droneId, int trackId) {
        return droneId + ":" + trackId;
    }
}
