package com.ssafy.droneisr.drone.repository.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ssafy.droneisr.drone.domain.Drone;
import com.ssafy.droneisr.drone.repository.DroneRepository;

/** {@link DroneRepository}의 JPA 구현({@code isr.persistence=jpa}일 때만 뜬다). */
public interface DroneJpaRepository extends JpaRepository<Drone, String>, DroneRepository {

    @Override
    default void insert(Drone drone) {
        save(drone);
    }

    // 같은 트랜잭션에서 읽은 엔티티라 변경 감지로 커밋 때 UPDATE된다. save는 이미 관리 중이면 아무것도 하지 않는다
    @Override
    default void update(Drone drone) {
        save(drone);
    }
}
