package com.ssafy.droneisr.report.repository.jpa;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.ssafy.droneisr.report.domain.ReportStatus;
import com.ssafy.droneisr.report.domain.SituationReport;
import com.ssafy.droneisr.report.repository.SituationReportRepository;

/** {@link SituationReportRepository}의 JPA 구현({@code isr.persistence=jpa}일 때만 뜬다). */
public interface SituationReportJpaRepository extends JpaRepository<SituationReport, Long>, SituationReportRepository {

    @Override
    @Query("""
            select r from SituationReport r join fetch r.alert a
            where a.drone.droneId = :droneId and r.status = :status
            order by a.detectedAt desc, a.id desc
            """)
    List<SituationReport> findWithAlertByDroneAndStatus(@Param("droneId") String droneId,
                                                        @Param("status") ReportStatus status);

    @Override
    default void insert(SituationReport report) {
        save(report);
    }

    // 같은 트랜잭션에서 읽은 엔티티라 변경 감지로 커밋 때 UPDATE된다
    @Override
    default void update(SituationReport report) {
        save(report);
    }
}
