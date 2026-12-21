package com.ssafy.droneisr.report.client;

import java.net.http.HttpClient;

import com.ssafy.droneisr.config.IsrProperties;

import org.springframework.http.MediaType;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * AI 서버 POST /api/report 호출(docs specs/04-api.md 3절).
 * 제한 시간은 isr.report-timeout(15초)이다. AI 서버는 12초에 먼저 끝내므로 보통은 AI 서버의 504가 먼저 온다.
 */
@Component
public class HttpReportClient implements ReportClient {

    private final RestClient restClient;

    public HttpReportClient(RestClient.Builder builder, IsrProperties props) {
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(props.reportTimeout()).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(props.reportTimeout());
        // 본문을 버퍼에 모아 Content-Length를 붙여 보낸다. 그대로 두면 chunked로 나가고, 그것을 읽지 못하는
        // 서버는 빈 요청으로 본다(요청은 경보 50건 이하라 작다)
        this.restClient = builder.baseUrl(props.aiBaseUrl())
                .requestFactory(new BufferingClientHttpRequestFactory(factory))
                .build();
    }

    @Override
    public ReportResponse requestReport(ReportRequest request) {
        ReportResponse response;
        try {
            response = restClient.post()
                    .uri("/api/report")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(ReportResponse.class);
        } catch (RestClientResponseException e) {
            // 400 VALIDATION_FAILED, 502 REPORT_FAILED, 503 REPORT_UNAVAILABLE, 504 REPORT_TIMEOUT. 본문에 code가 있다
            throw new ReportFailedException("AI 서버가 " + e.getStatusCode().value() + "로 답했다: "
                    + e.getResponseBodyAsString(), e);
        } catch (RestClientException e) {
            // 연결 실패, 제한 시간 초과, 응답을 읽지 못함
            throw new ReportFailedException("AI 서버에 보고를 요청하지 못했다: " + e.getMessage(), e);
        }
        if (response == null || response.summary() == null || response.summary().isBlank()) {
            throw new ReportFailedException("AI 서버가 빈 문장을 돌려줬다");
        }
        return response;
    }
}
