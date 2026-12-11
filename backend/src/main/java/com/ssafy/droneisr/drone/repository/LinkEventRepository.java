package com.ssafy.droneisr.drone.repository;

import java.util.List;

import com.ssafy.droneisr.drone.domain.LinkEvent;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LinkEventRepository extends JpaRepository<LinkEvent, Long> {

    List<LinkEvent> findByDrone_DroneIdOrderByChangedAtAsc(String droneId);
}
