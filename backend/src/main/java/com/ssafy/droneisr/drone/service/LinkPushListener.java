package com.ssafy.droneisr.drone.service;

import com.ssafy.droneisr.drone.dto.LinkStatusMessage;
import com.ssafy.droneisr.drone.event.LinkStateChangedEvent;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

// 두절, 복구가 기록되면 /topic/status로 대시보드에 보낸다. LinkRecorder는 이벤트만 발행하고 푸시는 모른다
@Slf4j
@Component
@RequiredArgsConstructor
public class LinkPushListener {

    private final SimpMessagingTemplate messagingTemplate;

    // 커밋된 뒤에만 보낸다. 기록이 실패(롤백)하면 보내지 않아, 화면과 DB의 상태가 어긋나지 않는다
    // 이벤트에 필요한 값이 다 있어서 DB를 다시 읽지 않는다
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChanged(LinkStateChangedEvent event) {
        try {
            messagingTemplate.convertAndSend("/topic/status", LinkStatusMessage.of(event));
        } catch (RuntimeException e) {
            log.warn("연결 상태 푸시 실패: droneId={}", event.droneId(), e);
        }
    }
}
