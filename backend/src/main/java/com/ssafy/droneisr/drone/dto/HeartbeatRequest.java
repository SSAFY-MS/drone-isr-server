package com.ssafy.droneisr.drone.dto;

import java.time.OffsetDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

// AI 서버가 1초마다 보낸다.
public record HeartbeatRequest(
        @NotBlank String droneId, // 어느 드론의 신호인가
        // AI 서버가 영상을 받고 있는가. false가 3초 넘게 이어지면 통신 두절로 본다.
        // boolean이면 값이 빠졌을 때 false가 되어 오판하므로, Boolean + @NotNull로 400을 낸다
        @NotNull Boolean streamOk,
        @PositiveOrZero Double fps, // AI 서버의 처리 속도. 화면 표시용이라 없어도 된다
        OffsetDateTime sentAt // AI 서버가 보낸 시각. 판단은 Spring이 받은 시각으로 하므로 쓰지 않는다
) {
}
