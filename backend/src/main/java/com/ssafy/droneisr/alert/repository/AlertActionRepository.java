package com.ssafy.droneisr.alert.repository;

import java.util.List;

import com.ssafy.droneisr.alert.domain.AlertAction;

/** 대응 이력(감사 로그) 저장소. 추가만 한다. 구현은 {@link AlertRepository}와 같이 스위치로 고른다. */
public interface AlertActionRepository {

    /** 저장하고 만들어진 id를 action에 채운다. */
    void insert(AlertAction action);

    /** 대응 시각 순. */
    List<AlertAction> findByAlertIdOrderByActedAtAsc(Long alertId);
}
