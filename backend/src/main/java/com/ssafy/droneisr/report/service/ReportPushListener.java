package com.ssafy.droneisr.report.service;

import com.ssafy.droneisr.report.dto.ReportPushMessage;
import com.ssafy.droneisr.report.event.ReportCompletedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// 보고 결과가 저장되면 /topic/reports로 대시보드에 보낸다. ReportRecorder는 이벤트만 발행하고 푸시는 모른다
@Slf4j
@Component
@RequiredArgsConstructor
public class ReportPushListener {

    private final SimpMessagingTemplate messagingTemplate;

    // 커밋된 뒤에만 보낸다. 저장이 롤백되면 보내지 않아 화면과 DB의 보고 상태가 어긋나지 않는다
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCompleted(ReportCompletedEvent event) {
        try {
            messagingTemplate.convertAndSend("/topic/reports", ReportPushMessage.of(event));
        } catch (RuntimeException e) {
            log.warn("보고 푸시 실패: droneId={}", event.droneId(), e);
        }
    }
}
