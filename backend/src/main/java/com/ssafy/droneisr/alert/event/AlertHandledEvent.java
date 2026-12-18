package com.ssafy.droneisr.alert.event;

// 지휘관이 경보를 승인, 무시했을 때 발행한다. AlertPushListener가 커밋 뒤에 받아 /topic/alerts로 보낸다
// AlertSavedEvent를 다시 쓰지 않는 이유: 그 이벤트는 B06에서 상황 보고 요청도 일으킨다
public record AlertHandledEvent(Long alertId) {
}
