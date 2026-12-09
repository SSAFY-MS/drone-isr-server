package com.ssafy.droneisr.report;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface SituationReportRepository extends JpaRepository<SituationReport, Long> {

    Optional<SituationReport> findByAlert_Id(Long alertId);
}
