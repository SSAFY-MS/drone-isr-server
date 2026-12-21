package com.ssafy.droneisr.report.client;

// AI 서버의 상황 보고 API. 테스트에서는 가짜 구현으로 바꿔 끼운다
public interface ReportClient {

    /** 200이면 응답을 돌려주고, 그 밖의 모든 경우는 ReportFailedException을 던진다. */
    ReportResponse requestReport(ReportRequest request);
}
