package com.ssafy.droneisr.alert;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface AlertRepository extends JpaRepository<Alert, Long>, JpaSpecificationExecutor<Alert> {

    /** 재전송 확인(멱등 키). */
    boolean existsByDrone_DroneIdAndTrackIdAndFrameId(String droneId, int trackId, int frameId);
}
