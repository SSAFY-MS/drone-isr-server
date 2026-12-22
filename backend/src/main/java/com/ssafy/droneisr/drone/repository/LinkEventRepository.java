package com.ssafy.droneisr.drone.repository;

import java.util.List;

import com.ssafy.droneisr.drone.domain.LinkEvent;

/** 연결 전이 이력 저장소. 추가만 한다. 구현은 {@link DroneRepository}와 같이 스위치로 고른다. */
public interface LinkEventRepository {

    void insert(LinkEvent event);

    /** 바뀐 시각 순. */
    List<LinkEvent> findByDroneIdOrderByChangedAtAsc(String droneId);

    /** 드론을 지울 때 그 드론의 연결 이력도 지운다. */
    void deleteByDroneId(String droneId);
}
