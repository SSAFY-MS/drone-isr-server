package com.ssafy.droneisr.drone.dto;

import java.time.OffsetDateTime;

import com.ssafy.droneisr.common.time.Times;
import com.ssafy.droneisr.drone.domain.Drone;
import com.ssafy.droneisr.drone.domain.LinkState;

// GET /api/drones/status의 한 항목 (docs specs/04-api.md). 대시보드 상단 상태 줄에 쓴다
public record DroneStatusResponse(
        String droneId,
        String name,
        LinkState linkState,          // CONNECTED / LINK_LOST
        OffsetDateTime lastSeenAt,    // 마지막 신호를 받은 시각(+09:00). 신호를 한 번도 못 받았으면 null
        Double fps                    // 마지막 신호의 fps. 메모리(LinkMonitor)에서 오며 신호 전이면 null
) {
    // 상태와 시각은 DB(Drone)에서, fps는 메모리(LinkMonitor.fpsOf)에서 받아 합친다
    public static DroneStatusResponse of(Drone drone, Double fps) {
        return new DroneStatusResponse(
                drone.getDroneId(),
                drone.getName(),
                drone.getLinkState(),
                Times.kst(drone.getLastSeenAt()),
                fps
        );
    }
}
