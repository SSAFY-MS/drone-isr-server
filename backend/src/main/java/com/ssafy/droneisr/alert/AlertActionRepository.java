package com.ssafy.droneisr.alert;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertActionRepository extends JpaRepository<AlertAction, Long> {

    List<AlertAction> findByAlert_IdOrderByActedAtAsc(Long alertId);
}
