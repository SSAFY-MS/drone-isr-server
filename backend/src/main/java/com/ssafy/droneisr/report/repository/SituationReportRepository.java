package com.ssafy.droneisr.report.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import com.ssafy.droneisr.report.domain.SituationReport;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SituationReportRepository extends JpaRepository<SituationReport, Long> {

    Optional<SituationReport> findByAlert_Id(Long alertId);

    /** 목록 조회에서 경보마다 따로 조회하지 않도록(N+1) 한 번에 가져온다. */
    List<SituationReport> findByAlert_IdIn(Collection<Long> alertIds);
}
