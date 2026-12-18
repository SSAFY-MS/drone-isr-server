package com.ssafy.droneisr.alert.dto;

import com.ssafy.droneisr.alert.domain.AlertAction;
import com.ssafy.droneisr.alert.domain.AlertStatus;

// 대응 응답 201 (docs specs/04-api.md 2절)
public record AlertActionResponse(Long actionId, Long alertId, AlertStatus status) {

    public static AlertActionResponse of(AlertAction action) {
        return new AlertActionResponse(action.getId(), action.getAlert().getId(), action.getAlert().getStatus());
    }
}
