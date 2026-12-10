package com.ssafy.droneisr.drone.event;

import java.time.Instant;

import com.ssafy.droneisr.drone.domain.LinkEventType;

/**
 * 드론의 연결 상태가 바뀌었을 때(LINK_LOST, RECOVERED) LinkRecorder가 발행한다.
 * 지금은 듣는 쪽이 없고, B04가 커밋 뒤에(AFTER_COMMIT) 받아 /topic/status로 대시보드에 푸시한다.
 */
public record LinkStateChangedEvent(
        String droneId,        // 상태가 바뀐 드론
        LinkEventType type,    // LINK_LOST(두절) 또는 RECOVERED(복구)
        Instant changedAt      // 바뀐 시각. 응답·푸시로 내보낼 때 Times.kst()로 +09:00을 붙인다
) {
}
