package com.ssafy.droneisr.report.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.ssafy.droneisr.report.domain.ReportStatus;
import com.ssafy.droneisr.report.domain.SituationReport;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SituationReportRepository extends JpaRepository<SituationReport, Long> {

    Optional<SituationReport> findByAlert_Id(Long alertId);

    /** 목록 조회에서 경보마다 따로 조회하지 않도록(N+1) 한 번에 가져온다. */
    List<SituationReport> findByAlert_IdIn(Collection<Long> alertIds);

    /**
     * 보고 연동(B06): 한 드론에서 상태가 status인 보고서 전부를 경보와 함께, 탐지 시각 최신순으로.
     * 탐지 시각으로 구간을 자르지 않으므로 늦게 도착한 경보도 빠지지 않는다(04-api 3절).
     */
    @Query("""
            select r from SituationReport r join fetch r.alert a
            where a.drone.droneId = :droneId and r.status = :status
            order by a.detectedAt desc, a.id desc
            """)
    List<SituationReport> findWithAlertByDroneAndStatus(@Param("droneId") String droneId,
                                                        @Param("status") ReportStatus status);
}
