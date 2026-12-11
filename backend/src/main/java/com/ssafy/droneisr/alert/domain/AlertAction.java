package com.ssafy.droneisr.alert.domain;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 지휘관 대응 이력(감사 로그). setter를 두지 않는다. 추가만 하고 수정·삭제하지 않는다. */
@Entity
@Table(name = "alert_action")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AlertAction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "alert_id", nullable = false)
    private Alert alert;

    @Enumerated(EnumType.STRING)
    @Column(name = "action_type", nullable = false, length = 16)
    private ActionType actionType;

    @Column(nullable = false, length = 50)
    private String operator;

    @Column(length = 500)
    private String memo;

    @Column(name = "acted_at", nullable = false)
    private Instant actedAt;

    public static AlertAction of(Alert alert, ActionType actionType, String operator, String memo, Instant actedAt) {
        AlertAction action = new AlertAction();
        action.alert = alert;
        action.actionType = actionType;
        action.operator = operator;
        action.memo = memo;
        action.actedAt = actedAt;
        return action;
    }
}
