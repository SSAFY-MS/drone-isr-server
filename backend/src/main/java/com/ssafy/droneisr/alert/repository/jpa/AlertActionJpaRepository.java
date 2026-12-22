package com.ssafy.droneisr.alert.repository.jpa;

import org.springframework.data.jpa.repository.JpaRepository;

import com.ssafy.droneisr.alert.domain.AlertAction;
import com.ssafy.droneisr.alert.repository.AlertActionRepository;

/** {@link AlertActionRepository}의 JPA 구현({@code isr.persistence=jpa}일 때만 뜬다). */
public interface AlertActionJpaRepository extends JpaRepository<AlertAction, Long>, AlertActionRepository {

    @Override
    default void insert(AlertAction action) {
        save(action);
    }
}
