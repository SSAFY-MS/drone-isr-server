package com.ssafy.droneisr.drone.controller;

import com.ssafy.droneisr.drone.dto.HeartbeatRequest;
import com.ssafy.droneisr.drone.service.LinkMonitor;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

// AI 서버가 1초마다 보내는 연결 상태 신호의 입구. 판단은 LinkMonitor가 한다
@RestController
@RequiredArgsConstructor
public class HeartbeatController {

    private final LinkMonitor linkMonitor;

    // 받으면 204(본문 없음). 형식 오류는 400, 없는 드론은 404(LinkRecorder.touch()가 던짐)
    // // 드론 연결 상태 신호를 LinkMonitor에 넘긴다
    @PostMapping("/api/heartbeat")
    public ResponseEntity<Void> receive(@Valid @RequestBody HeartbeatRequest request) {
        linkMonitor.onHeartbeat(request.droneId(), request.streamOk(), request.fps());
        return ResponseEntity.noContent().build();
    }
}
