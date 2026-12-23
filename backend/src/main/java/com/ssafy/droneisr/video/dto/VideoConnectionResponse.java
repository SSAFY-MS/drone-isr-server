package com.ssafy.droneisr.video.dto;

import java.time.OffsetDateTime;

import com.ssafy.droneisr.common.time.Times;
import com.ssafy.droneisr.video.domain.VideoConnection;

// 영상 연결 한 건. registeredBy는 연결한 사람 이름, removable은 지금 로그인한 사람이 해제할 수 있는지다
public record VideoConnectionResponse(String droneId, int slot, String streamUrl, String registeredBy,
                                      OffsetDateTime createdAt, boolean removable) {

    public static VideoConnectionResponse of(VideoConnection c, boolean removable) {
        return new VideoConnectionResponse(c.getDrone().getDroneId(), c.getSlot(), c.getStreamUrl(),
                c.getRegisteredBy().getName(), Times.kst(c.getCreatedAt()), removable);
    }
}
