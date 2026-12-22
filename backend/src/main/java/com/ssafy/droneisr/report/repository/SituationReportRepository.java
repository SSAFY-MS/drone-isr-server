package com.ssafy.droneisr.report.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.ssafy.droneisr.report.domain.ReportStatus;
import com.ssafy.droneisr.report.domain.SituationReport;

/**
 * 상황 보고 저장소. 구현은 {@code isr.persistence} 스위치로 하나만 뜬다
 * (mybatis: {@code mybatis.SituationReportMapper}, jpa: {@code jpa.SituationReportJpaRepository}).
 */
public interface SituationReportRepository {

    /** 저장하고 만들어진 id를 report에 채운다. 경보당 1건이라 겹치면 DataIntegrityViolationException. */
    void insert(SituationReport report);

    /** 문장, 생성 시간, 상태를 저장한다. */
    void update(SituationReport report);

    Optional<SituationReport> findByAlertId(Long alertId);

    /** 목록 조회에서 경보마다 따로 조회하지 않도록(N+1) 한 번에 가져온다. */
    List<SituationReport> findByAlertIdIn(Collection<Long> alertIds);

    List<SituationReport> findByIdIn(Collection<Long> ids);

    /**
     * 보고 연동(B06): 한 드론에서 상태가 status인 보고서 전부를 경보와 함께, 탐지 시각 최신순으로.
     * 탐지 시각으로 구간을 자르지 않으므로 늦게 도착한 경보도 빠지지 않는다(04-api 3절).
     */
    List<SituationReport> findWithAlertByDroneAndStatus(String droneId, ReportStatus status);
}
