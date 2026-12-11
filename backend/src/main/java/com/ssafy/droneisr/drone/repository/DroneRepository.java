package com.ssafy.droneisr.drone.repository;

import com.ssafy.droneisr.drone.domain.Drone;

import org.springframework.data.jpa.repository.JpaRepository;

public interface DroneRepository extends JpaRepository<Drone, String> {
}
