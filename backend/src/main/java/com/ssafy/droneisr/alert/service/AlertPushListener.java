package com.ssafy.droneisr.alert.service;

import com.ssafy.droneisr.alert.dto.AlertPushMessage;
import com.ssafy.droneisr.alert.event.AlertHandledEvent;
import com.ssafy.droneisr.alert.event.AlertSavedEvent;
import com.ssafy.droneisr.alert.repository.AlertRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// 경보가 저장되거나 대응되면 /topic/alerts로 대시보드에 보낸다. 서비스는 이벤트만 발행하고 푸시는 모른다
@Slf4j
@Component
@RequiredArgsConstructor
public class AlertPushListener {

    private final AlertRepository alertRepository;
    private final SimpMessagingTemplate messagingTemplate;

    // 커밋된 뒤에만 보낸다. 저장이 롤백되면 이 메서드는 불리지 않아, 대시보드에 DB에 없는 경보가 뜨지 않는다
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onSaved(AlertSavedEvent event) {
        push(event.alertId());
    }

    // 대응 결과도 같은 토픽, 같은 형식으로 보낸다. 대시보드는 같은 alertId의 줄을 바꾼다
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onHandled(AlertHandledEvent event) {
        push(event.alertId());
    }

    // 푸시가 실패해도 로그만 남긴다. 예외를 밖으로 던지면 저장은 됐는데 요청한 쪽이 500을 받는다
    private void push(Long alertId) {
        try {
            alertRepository.findById(alertId).ifPresent(alert ->
                    messagingTemplate.convertAndSend("/topic/alerts", AlertPushMessage.of(alert)));
        } catch (RuntimeException e) {
            log.warn("경보 푸시 실패: alertId={}", alertId, e);
        }
    }
}
