package com.ssafy.droneisr.drone.service;

import java.time.Clock;
import java.time.Instant;

import com.ssafy.droneisr.config.IsrProperties;
import com.ssafy.droneisr.drone.domain.Drone;
import com.ssafy.droneisr.drone.repository.DroneRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 기동할 때 {@code isr.seed-drones}의 드론을 없으면 등록한다(docs 05-db.md의 UAV-01 초기 데이터).
 * data.sql 대신 쓰는 이유: H2(테스트)와 MySQL·PostgreSQL에서 똑같이 동작하고, 이미 있으면 건너뛴다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DroneSeeder implements ApplicationRunner {

    private final DroneRepository droneRepository;
    private final IsrProperties properties;
    private final Clock clock;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        for (String droneId : properties.seedDrones()) {
            if (!droneRepository.existsById(droneId)) {
                droneRepository.insert(Drone.seed(droneId, Instant.now(clock)));
                log.info("드론 등록: {}", droneId);
            }
        }
    }
}
