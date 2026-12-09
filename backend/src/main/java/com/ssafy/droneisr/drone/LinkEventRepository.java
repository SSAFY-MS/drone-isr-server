package com.ssafy.droneisr.drone;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LinkEventRepository extends JpaRepository<LinkEvent, Long> {

    List<LinkEvent> findByDrone_DroneIdOrderByChangedAtAsc(String droneId);
}
