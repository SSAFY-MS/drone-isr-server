package com.ssafy.droneisr.drone.dto;

import java.time.OffsetDateTime;

import com.ssafy.droneisr.common.time.Times;
import com.ssafy.droneisr.drone.domain.LinkEventType;
import com.ssafy.droneisr.drone.event.LinkStateChangedEvent;

// /topic/status로 보내는 내용 (docs specs/04-api.md 5절)
public record LinkStatusMessage(
        String droneId,
        LinkEventType state,        // LINK_LOST / RECOVERED. 명세 이름이 state라 이벤트의 type을 옮겨 담는다
        OffsetDateTime changedAt    // +09:00
) {
    public static LinkStatusMessage of(LinkStateChangedEvent event) {
        return new LinkStatusMessage(event.droneId(), event.type(), Times.kst(event.changedAt()));
    }
}
