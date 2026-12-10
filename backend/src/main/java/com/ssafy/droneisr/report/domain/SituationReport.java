package com.ssafy.droneisr.report.domain;

import java.time.Instant;

import com.ssafy.droneisr.alert.domain.Alert;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 경보 1건당 상황 보고 1건(alert_id UNIQUE). 경보 저장 직후 PENDING으로 만들고, 결과에 따라 DONE/FAILED. */
@Entity
@Table(name = "situation_report")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SituationReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "alert_id", nullable = false, unique = true)
    private Alert alert;

    @Column(columnDefinition = "text")
    private String summary;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ReportStatus status;

    @Column(name = "latency_ms")
    private Integer latencyMs;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    public static SituationReport pending(Alert alert, Instant createdAt) {
        SituationReport report = new SituationReport();
        report.alert = alert;
        report.status = ReportStatus.PENDING;
        report.createdAt = createdAt;
        return report;
    }

    public void done(String summary, int latencyMs) {
        this.summary = summary;
        this.latencyMs = latencyMs;
        this.status = ReportStatus.DONE;
    }

    public void fail() {
        this.status = ReportStatus.FAILED;
    }
}
