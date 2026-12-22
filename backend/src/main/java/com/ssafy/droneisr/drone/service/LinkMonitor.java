package com.ssafy.droneisr.drone.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

import com.ssafy.droneisr.config.IsrProperties;
import com.ssafy.droneisr.drone.domain.Drone;
import com.ssafy.droneisr.drone.domain.LinkEventType;
import com.ssafy.droneisr.drone.domain.LinkState;
import com.ssafy.droneisr.drone.repository.DroneRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 드론마다 연결 상태를 메모리에 들고 두절과 복구를 판단한다. DB 기록은 LinkRecorder에 맡긴다.
 * 신호(요청 스레드)와 1초 검사(스케줄러 스레드)가 같은 맵을 만지므로 모든 메서드를 synchronized로 묶는다.
 * 잠금 하나로 전부 묶기, 잠금 안에서 DB 기록하기는 시연 규모라 일부러 단순하게 둔다(my-notes 09 1~3번).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LinkMonitor {

    private final LinkRecorder recorder;
    private final DroneRepository droneRepository;
    private final IsrProperties props;
    private final Clock clock;

    private final Map<String, Link> links = new HashMap<>();

    // 드론 1대의 메모장
    private static final class Link {
        LinkState state;
        Instant lastSeen;          // 마지막 신호 시각. 기동 시에는 기동 시각
        Instant streamDownSince;   // streamOk=false가 처음 시작된 시각. 정상이면 null
        Double fps;                // 마지막 신호의 fps. 신호 전이면 null

        Link(LinkState state, Instant lastSeen) {
            this.state = state;
            this.lastSeen = lastSeen;
        }
    }

    // 서버가 다 뜬 뒤(DroneSeeder 이후) DB의 드론을 읽는다. lastSeen을 기동 시각으로 두어, 3초 안에 신호가 없으면 두절이 된다
    @EventListener(ApplicationReadyEvent.class)
    public synchronized void loadDrones() {
        Instant now = clock.instant();
        for (Drone drone : droneRepository.findAllByOrderByDroneIdAsc()) {
            links.put(drone.getDroneId(), new Link(drone.getLinkState(), now));
        }
    }

    // 신호를 받을 때마다. 없는 드론이면 touch()에서 404 예외가 나고 메모리는 건드리지 않는다
    public synchronized void onHeartbeat(String droneId, boolean streamOk, Double fps) {
        Instant now = clock.instant();
        recorder.touch(droneId, now);

        // 기동 뒤 DB에 추가된 드론은 맵에 없으므로 여기서 만든다
        Link link = links.computeIfAbsent(droneId, id -> new Link(LinkState.CONNECTED, now));
        link.lastSeen = now;
        link.fps = fps;
        if (streamOk) {
            link.streamDownSince = null;
        } else if (link.streamDownSince == null) {
            link.streamDownSince = now;   // 처음 끊긴 시각만 남긴다. 이어지는 false로 덮어쓰지 않는다
        }

        if (link.state == LinkState.LINK_LOST && streamOk) {
            recorder.record(droneId, LinkEventType.RECOVERED, now);   // 기록 먼저: 실패하면 메모리는 LINK_LOST로 남는다
            link.state = LinkState.CONNECTED;
        }
    }

    // 1초마다 CONNECTED 드론만 본다. 이미 LINK_LOST면 건너뛰므로 두절이 이어져도 기록은 1번이다
    @Scheduled(fixedRate = 1000)
    public synchronized void check() {
        Instant now = clock.instant();
        links.forEach((droneId, link) -> {
            if (link.state != LinkState.CONNECTED) {
                return;
            }
            boolean silent = over(link.lastSeen, now);
            boolean streamDown = link.streamDownSince != null && over(link.streamDownSince, now);
            if (silent || streamDown) {
                // 기록 먼저: 실패하면 메모리는 CONNECTED로 남아 1초 뒤 다시 시도한다.
                // 한 드론의 실패가 다른 드론 검사를 막지 않도록 드론마다 잡는다
                try {
                    recorder.record(droneId, LinkEventType.LINK_LOST, now);
                    link.state = LinkState.LINK_LOST;
                } catch (RuntimeException e) {
                    log.warn("LINK_LOST 기록 실패, 다음 검사에서 다시 시도한다: {}", droneId, e);
                }
            }
        });
    }

    // 드론 관리에서 새로 등록하면 기동 때와 같이 지금을 마지막 신호로 두고 감시를 시작한다(3초 안에 신호가 없으면 두절)
    public synchronized void track(String droneId) {
        links.put(droneId, new Link(LinkState.CONNECTED, clock.instant()));
    }

    // 드론을 지우면 감시를 멈춘다. 지운 드론의 두절을 기록하려다 실패하는 일이 없게
    public synchronized void forget(String droneId) {
        links.remove(droneId);
    }

    // 상태 조회 API용. 신호를 아직 못 받았으면 null
    public synchronized Double fpsOf(String droneId) {
        Link link = links.get(droneId);
        return link == null ? null : link.fps;
    }

    // "3초 넘게"이므로 정확히 3초는 아직 아니다 (B02 지연 판정과 같은 규칙)
    private boolean over(Instant since, Instant now) {
        return Duration.between(since, now).compareTo(props.linkLostThreshold()) > 0;
    }
}
