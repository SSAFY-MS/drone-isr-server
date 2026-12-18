package com.ssafy.droneisr.alert.repository;

import java.util.Optional;

import com.ssafy.droneisr.alert.domain.Alert;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface AlertRepository extends JpaRepository<Alert, Long>, JpaSpecificationExecutor<Alert> {

    /** 재전송 확인(멱등 키). */
    boolean existsByDrone_DroneIdAndTrackIdAndFrameId(String droneId, int trackId, int frameId);

    // 대응할 때 쓴다. 행을 잠가(select ... for update) 두 지휘관이 동시에 눌러도 한 명씩 처리된다
    // 뒤에 온 쪽은 앞쪽 커밋을 기다렸다가 바뀐 상태(APPROVED 등)를 읽고 409를 받는다
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Alert a where a.id = :id")
    Optional<Alert> findByIdForUpdate(Long id);
}
