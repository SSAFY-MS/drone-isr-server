package com.ssafy.droneisr.drone.dto;

import java.time.OffsetDateTime;

import com.ssafy.droneisr.common.time.Times;
import com.ssafy.droneisr.drone.domain.Drone;
import com.ssafy.droneisr.drone.domain.LinkState;
import com.ssafy.droneisr.member.domain.Member;

// 드론 목록·상세(F1302) 응답. 등록자(작성자) 정보를 함께 준다. editable은 지금 로그인한 사람이 수정·삭제할 수 있는지다
public record DroneResponse(String droneId, String name, String model, String memo, LinkState linkState,
                            OffsetDateTime lastSeenAt, Registrant registeredBy, OffsetDateTime createdAt,
                            OffsetDateTime updatedAt, boolean editable) {

    // 등록자. 기동 때 넣은 초기 드론은 null
    public record Registrant(String username, String name) {
    }

    public static DroneResponse of(Drone d, boolean editable) {
        Member m = d.getRegisteredBy();
        return new DroneResponse(d.getDroneId(), d.getName(), d.getModel(), d.getMemo(), d.getLinkState(),
                Times.kst(d.getLastSeenAt()), m == null ? null : new Registrant(m.getUsername(), m.getName()),
                Times.kst(d.getCreatedAt()), Times.kst(d.getUpdatedAt()), editable);
    }
}
