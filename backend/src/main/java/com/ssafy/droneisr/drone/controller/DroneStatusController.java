package com.ssafy.droneisr.drone.controller;

import java.util.List;

import com.ssafy.droneisr.drone.dto.DroneStatusResponse;
import com.ssafy.droneisr.drone.repository.DroneRepository;
import com.ssafy.droneisr.drone.service.LinkMonitor;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

// 대시보드 상단 상태 줄용 드론 상태 조회. 조회만 하는 짧은 API라 서비스 없이 저장소를 바로 쓴다
@RestController
@RequiredArgsConstructor
public class DroneStatusController {

    private final DroneRepository droneRepository;
    private final LinkMonitor linkMonitor;

    // 드론 ID순. 상태와 마지막 수신 시각은 DB에서, fps는 메모리(LinkMonitor)에서 가져와 합친다
    @GetMapping("/api/drones/status")
    public List<DroneStatusResponse> getDroneStatuses() {
        return droneRepository.findAll(Sort.by("droneId"))
                .stream()
                .map(drone -> DroneStatusResponse.of(drone, linkMonitor.fpsOf(drone.getDroneId())))
                .toList();
    }
}
