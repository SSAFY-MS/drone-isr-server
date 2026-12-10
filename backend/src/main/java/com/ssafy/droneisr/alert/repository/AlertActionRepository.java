package com.ssafy.droneisr.alert.repository;

import java.util.List;

import com.ssafy.droneisr.alert.domain.AlertAction;

import org.springframework.data.jpa.repository.JpaRepository;

public interface AlertActionRepository extends JpaRepository<AlertAction, Long> {

    List<AlertAction> findByAlert_IdOrderByActedAtAsc(Long alertId);
}
