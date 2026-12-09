package com.ssafy.droneisr.alert;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertRepository extends JpaRepository<Alert, Long> {

    /** 재전송 확인(멱등 키). */
    boolean existsByDrone_DroneIdAndTrackIdAndFrameId(String droneId, int trackId, int frameId);
}
