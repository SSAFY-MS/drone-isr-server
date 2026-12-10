package com.ssafy.droneisr.drone.domain;

/** 연결 상태 전이 이력의 종류 ({@code link_event.state}). {@link LinkState}와 값이 다르다. */
public enum LinkEventType {
    LINK_LOST,
    RECOVERED
}
