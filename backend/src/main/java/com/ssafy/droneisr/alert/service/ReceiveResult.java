package com.ssafy.droneisr.alert.service;

/**
 * 경보 접수 결과. 컨트롤러는 CREATED면 201, 나머지는 200으로 돌려준다.
 */
public record ReceiveResult(Outcome outcome, Long alertId) {

    public enum Outcome {
        /** 새로 저장했다 */
        CREATED,
        /** droneId + trackId + frameId가 같은 요청이 이미 있다(재전송) */
        DUPLICATE,
        /** 같은 droneId + trackId가 30초 안에 이미 저장됐다 */
        THROTTLED
    }

    public static ReceiveResult created(Long alertId) {
        return new ReceiveResult(Outcome.CREATED, alertId);
    }

    public static ReceiveResult duplicate() {
        return new ReceiveResult(Outcome.DUPLICATE, null);
    }

    public static ReceiveResult throttled() {
        return new ReceiveResult(Outcome.THROTTLED, null);
    }

    public boolean isCreated() {
        return outcome == Outcome.CREATED;
    }
}
