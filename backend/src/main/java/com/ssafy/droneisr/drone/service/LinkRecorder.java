package com.ssafy.droneisr.drone.service;

import java.time.Instant;

import com.ssafy.droneisr.common.error.BusinessException;
import com.ssafy.droneisr.common.error.ErrorCode;
import com.ssafy.droneisr.drone.domain.Drone;
import com.ssafy.droneisr.drone.domain.LinkEvent;
import com.ssafy.droneisr.drone.domain.LinkEventType;
import com.ssafy.droneisr.drone.domain.LinkState;
import com.ssafy.droneisr.drone.event.LinkStateChangedEvent;
import com.ssafy.droneisr.drone.repository.DroneRepository;
import com.ssafy.droneisr.drone.repository.LinkEventRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 연결 상태에 관한 DB 쓰기만 맡는다. 판단(언제 두절인가)은 LinkMonitor가 한다.
 * LinkMonitor와 나눈 이유: @Scheduled check()가 같은 클래스의 @Transactional 메서드를 부르면
 * 프록시를 거치지 않아 트랜잭션이 걸리지 않는다. 다른 빈에 있어야 걸린다.
 */
@Component
@RequiredArgsConstructor
public class LinkRecorder {

    private final DroneRepository droneRepository;
    private final LinkEventRepository linkEventRepository;
    private final ApplicationEventPublisher events;

    // 신호를 받을 때마다: 마지막 수신 시각을 갱신한다. 없는 드론이면 404 DRONE_NOT_FOUND.
    @Transactional
    public void touch(String droneId, Instant now) {
        Drone drone = findDrone(droneId);
        drone.touch(now);
        droneRepository.update(drone);   // MyBatis에는 변경 감지가 없으므로 두 방식 모두 직접 저장한다
    }

    // 상태가 바뀔 때만: 드론 상태를 바꾸고, 전이 이력을 남기고, 이벤트를 발행한다.
    // 셋이 한 트랜잭션이라 중간에 실패하면 모두 되돌아간다.
    @Transactional
    public void record(String droneId, LinkEventType type, Instant now) {
        Drone drone = findDrone(droneId);
        drone.changeLinkState(type == LinkEventType.LINK_LOST ? LinkState.LINK_LOST : LinkState.CONNECTED);
        droneRepository.update(drone);
        linkEventRepository.insert(LinkEvent.of(drone, type, now));
        events.publishEvent(new LinkStateChangedEvent(droneId, type, now));
    }

    private Drone findDrone(String droneId) {
        return droneRepository.findById(droneId)
                .orElseThrow(() -> new BusinessException(ErrorCode.DRONE_NOT_FOUND, "없는 드론이다: " + droneId));
    }
}
