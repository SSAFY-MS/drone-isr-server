package com.ssafy.droneisr.report.client;

// 상황 보고 문장 생성(구현은 OllamaReportClient, 07-spec-review 27번). 테스트에서는 가짜 구현으로 바꿔 끼운다
public interface ReportClient {

    /** 사실 검사를 통과한 문장을 돌려주고, 그 밖의 모든 경우는 ReportFailedException을 던진다. */
    ReportResponse requestReport(ReportRequest request);
}
