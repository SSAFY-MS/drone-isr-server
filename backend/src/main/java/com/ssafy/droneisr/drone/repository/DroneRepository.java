package com.ssafy.droneisr.drone.repository;

import java.util.List;
import java.util.Optional;

import com.ssafy.droneisr.drone.domain.Drone;

/**
 * 드론 저장소. 서비스는 이 인터페이스만 안다. 구현은 {@code isr.persistence} 스위치로 하나만 뜬다
 * (mybatis: {@code mybatis.DroneMapper}, jpa: {@code jpa.DroneJpaRepository}).
 * 값을 바꾼 뒤에는 {@link #update}를 불러야 한다(MyBatis에는 변경 감지가 없다).
 */
public interface DroneRepository {

    Optional<Drone> findById(String droneId);

    boolean existsById(String droneId);

    /** 드론 ID 순. */
    List<Drone> findAllByOrderByDroneIdAsc();

    void insert(Drone drone);

    /** 이름, 연결 상태, 마지막 수신 시각을 저장한다. */
    void update(Drone drone);
}
