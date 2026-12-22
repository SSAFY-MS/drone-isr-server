package com.ssafy.droneisr.alert.repository;

import java.util.List;
import java.util.Optional;

import com.ssafy.droneisr.alert.domain.Alert;
import com.ssafy.droneisr.alert.dto.AlertSearchCondition;

/**
 * 경보 저장소. 서비스는 이 인터페이스만 안다. 구현은 {@code isr.persistence} 스위치로 하나만 뜬다
 * (mybatis: {@code mybatis.AlertMapper}, jpa: {@code jpa.AlertJpaRepository}).
 */
public interface AlertRepository {

    Optional<Alert> findById(Long id);

    /**
     * 대응할 때 쓴다. 행을 잠가(select ... for update) 두 지휘관이 동시에 눌러도 한 명씩 처리된다.
     * 뒤에 온 쪽은 앞쪽 커밋을 기다렸다가 바뀐 상태(APPROVED 등)를 읽고 409를 받는다.
     */
    Optional<Alert> findByIdForUpdate(Long id);

    /** 재전송 확인(멱등 키 droneId + trackId + frameId). */
    boolean existsByIdempotencyKey(String droneId, int trackId, int frameId);

    /** 이 드론의 경보가 하나라도 있는가(드론 삭제 전 확인). */
    boolean existsByDroneId(String droneId);

    /** 저장하고 만들어진 id를 alert에 채운다. 멱등 키가 겹치면 DataIntegrityViolationException. */
    void insert(Alert alert);

    /** 상태를 저장한다(대응). */
    void update(Alert alert);

    /** 경보 이력: 조건에 맞는 경보를 탐지 시각 최신순(같으면 id 큰 순)으로 offset부터 limit건. */
    List<Alert> search(AlertSearchCondition cond, int offset, int limit);

    /** search와 같은 조건의 전체 건수. */
    long countMatching(AlertSearchCondition cond);

    /** id 순 전체. 테스트에서 쓴다. */
    List<Alert> findAll();

    long count();
}
