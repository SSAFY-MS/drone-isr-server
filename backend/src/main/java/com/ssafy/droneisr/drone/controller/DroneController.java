package com.ssafy.droneisr.drone.controller;

import java.net.URI;
import java.util.List;

import com.ssafy.droneisr.drone.dto.DroneCreateRequest;
import com.ssafy.droneisr.drone.dto.DroneResponse;
import com.ssafy.droneisr.drone.dto.DroneUpdateRequest;
import com.ssafy.droneisr.drone.service.DroneService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 드론 관리(도메인 데이터 F1301~F1304). 로그인한 사람이 부른다. 수정·삭제는 등록한 사람 또는 관리자
// 대시보드 상단의 상태 조회(GET /api/drones/status)는 DroneStatusController에 그대로 있다
@RestController
@RequestMapping("/api/drones")
@RequiredArgsConstructor
public class DroneController {

    private final DroneService droneService;

    // 드론 ID 순, 등록자 포함
    @GetMapping
    public List<DroneResponse> list(@AuthenticationPrincipal Jwt jwt) {
        return droneService.list(jwt.getSubject());
    }

    @GetMapping("/{droneId}")
    public DroneResponse get(@PathVariable String droneId, @AuthenticationPrincipal Jwt jwt) {
        return droneService.get(droneId, jwt.getSubject());
    }

    // 201 + 등록한 드론. 드론 ID가 이미 있으면 409 DRONE_ID_TAKEN
    @PostMapping
    public ResponseEntity<DroneResponse> create(@Valid @RequestBody DroneCreateRequest request,
                                                @AuthenticationPrincipal Jwt jwt) {
        DroneResponse created = droneService.create(request, jwt.getSubject());
        return ResponseEntity.created(URI.create("/api/drones/" + created.droneId())).body(created);
    }

    // 이름, 모델, 메모를 바꾼다. 남의 드론이면 403
    @PutMapping("/{droneId}")
    public DroneResponse update(@PathVariable String droneId, @Valid @RequestBody DroneUpdateRequest request,
                                @AuthenticationPrincipal Jwt jwt) {
        return droneService.update(droneId, request, jwt.getSubject());
    }

    // 204. 경보 기록이 있으면 409 DRONE_HAS_ALERTS, 남의 드론이면 403
    @DeleteMapping("/{droneId}")
    public ResponseEntity<Void> delete(@PathVariable String droneId, @AuthenticationPrincipal Jwt jwt) {
        droneService.delete(droneId, jwt.getSubject());
        return ResponseEntity.noContent().build();
    }
}
