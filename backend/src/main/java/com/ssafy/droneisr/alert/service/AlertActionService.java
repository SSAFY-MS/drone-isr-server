package com.ssafy.droneisr.alert.service;

import java.time.Clock;
import java.time.Instant;

import com.ssafy.droneisr.alert.domain.Alert;
import com.ssafy.droneisr.alert.domain.AlertAction;
import com.ssafy.droneisr.alert.dto.AlertActionRequest;
import com.ssafy.droneisr.alert.dto.AlertActionResponse;
import com.ssafy.droneisr.alert.event.AlertHandledEvent;
import com.ssafy.droneisr.alert.repository.AlertActionRepository;
import com.ssafy.droneisr.alert.repository.AlertRepository;
import com.ssafy.droneisr.common.error.BusinessException;
import com.ssafy.droneisr.common.error.ErrorCode;

import lombok.RequiredArgsConstructor;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 지휘관 대응(승인, 무시)을 처리한다 (F5). AlertController가 부른다
@Service
@RequiredArgsConstructor
public class AlertActionService {

    private final AlertRepository alertRepository;
    private final AlertActionRepository actionRepository;
    private final ApplicationEventPublisher events;
    private final Clock clock;

    // 1. 경보를 잠그고 읽는다(없으면 404) → 2. 상태 변경(NEW가 아니면 409) → 3. 이력 저장 → 4. 이벤트 발행
    // 2에서 409가 나면 3까지 가지 않으므로 이력이 남지 않는다
    @Transactional
    public AlertActionResponse act(Long alertId, AlertActionRequest req, String operator) {
        Alert alert = alertRepository.findByIdForUpdate(alertId)
                .orElseThrow(() -> new BusinessException(ErrorCode.ALERT_NOT_FOUND, "없는 경보다: " + alertId));

        alert.handle(req.actionType());
        alertRepository.update(alert);
        AlertAction action = AlertAction.of(alert, req.actionType(), operator, req.memo(), Instant.now(clock));
        actionRepository.insert(action);

        events.publishEvent(new AlertHandledEvent(alertId));
        return AlertActionResponse.of(action);
    }
}
