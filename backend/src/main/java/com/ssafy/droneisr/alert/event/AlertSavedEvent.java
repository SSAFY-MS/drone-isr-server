package com.ssafy.droneisr.alert.event;

/**
 * 경보를 새로 저장했을 때 발행한다. 지금은 듣는 쪽이 없고,
 * B04(/topic/alerts 푸시)와 B06(상황 보고 요청)이 커밋 뒤에(AFTER_COMMIT) 이 이벤트를 받는다.
 */
public record AlertSavedEvent(Long alertId, String droneId) {
}
