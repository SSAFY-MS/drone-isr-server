package com.ssafy.droneisr.report.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import com.sun.net.httpserver.HttpServer;
import com.ssafy.droneisr.config.IsrProperties;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/**
 * AI 서버 POST /api/report 호출. 실제 HTTP로 확인하려고 JDK 내장 서버를 가짜 AI 서버로 띄운다.
 * 200만 성공이고, 오류 응답, 제한 시간 초과, 연결 실패, 빈 문장은 모두 ReportFailedException이다(04-api 6절).
 */
class HttpReportClientTest {

    private HttpServer server;
    private final AtomicReference<String> receivedBody = new AtomicReference<>();
    private final AtomicReference<String> receivedLength = new AtomicReference<>();

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void 성공하면_문장과_지연을_돌려주고_명세_형식으로_요청한다() throws IOException {
        start(200, "{\"summary\":\"15시 05분 UAV-01 구역에서 차량 1대가 새로 포착되었다.\",\"model\":\"qwen3:4b\",\"latencyMs\":1340}", 0);

        ReportResponse res = client(Duration.ofSeconds(2)).requestReport(request());

        assertThat(res.summary()).isEqualTo("15시 05분 UAV-01 구역에서 차량 1대가 새로 포착되었다.");
        assertThat(res.latencyMs()).isEqualTo(1340);
        assertThat(receivedBody.get())
                .contains("\"droneId\":\"UAV-01\"")
                .contains("\"trackId\":7")
                .contains("\"className\":\"car\"")
                .contains("\"detectedAt\":\"2026-12-07T15:05:12+09:00\"");   // 숫자가 아니라 +09:00 문자열
        // chunked가 아니라 길이를 붙여 보낸다(chunked를 읽지 못하는 서버가 빈 요청으로 보던 문제)
        assertThat(receivedLength.get()).isEqualTo(String.valueOf(receivedBody.get().getBytes(StandardCharsets.UTF_8).length));
    }

    @Test
    void AI_서버의_오류_응답은_실패다() throws IOException {
        start(504, "{\"code\":\"REPORT_TIMEOUT\",\"message\":\"보고 생성 시간 초과\"}", 0);

        assertThatThrownBy(() -> client(Duration.ofSeconds(2)).requestReport(request()))
                .isInstanceOf(ReportFailedException.class)
                .hasMessageContaining("504")
                .hasMessageContaining("REPORT_TIMEOUT");
    }

    @Test
    void 제한_시간을_넘기면_실패다() throws IOException {
        start(200, "{\"summary\":\"늦은 문장\",\"model\":\"m\",\"latencyMs\":1}", 1500);

        assertThatThrownBy(() -> client(Duration.ofMillis(300)).requestReport(request()))
                .isInstanceOf(ReportFailedException.class);
    }

    @Test
    void AI_서버가_꺼져_있으면_실패다() throws IOException {
        int port;
        try (ServerSocket s = new ServerSocket(0)) {
            port = s.getLocalPort();   // 비어 있는 포트를 얻고 닫는다
        }
        ReportClient client = new HttpReportClient(RestClient.builder(), props("http://127.0.0.1:" + port, Duration.ofSeconds(1)));

        assertThatThrownBy(() -> client.requestReport(request())).isInstanceOf(ReportFailedException.class);
    }

    @Test
    void 빈_문장은_실패다() throws IOException {
        start(200, "{\"summary\":\"  \",\"model\":\"m\",\"latencyMs\":1}", 0);

        assertThatThrownBy(() -> client(Duration.ofSeconds(2)).requestReport(request()))
                .isInstanceOf(ReportFailedException.class);
    }

    // ── 보조 ───────────────────────────────────────────────

    private void start(int status, String body, long delayMs) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/report", exchange -> {
            receivedLength.set(exchange.getRequestHeaders().getFirst("Content-Length"));
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            try {
                exchange.sendResponseHeaders(status, bytes.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(bytes);
                }
            } catch (IOException ignored) {
                // 제한 시간 시험에서는 클라이언트가 먼저 끊는다
            }
        });
        server.start();
    }

    private ReportClient client(Duration timeout) {
        // Spring Boot 설정이 없는 기본 빌더로도 detectedAt이 문자열로 나가는지 본다(ReportRequest의 @JsonFormat)
        return new HttpReportClient(RestClient.builder(), props("http://127.0.0.1:" + server.getAddress().getPort(), timeout));
    }

    private static IsrProperties props(String aiBaseUrl, Duration timeout) {
        return new IsrProperties(Duration.ofSeconds(3), Duration.ofSeconds(30), Duration.ofSeconds(5),
                timeout, Duration.ofSeconds(10), 50, aiBaseUrl, List.of("UAV-01"));
    }

    private static ReportRequest request() {
        return new ReportRequest("UAV-01", List.of(
                new ReportRequest.Item(7, "car", 0.91, OffsetDateTime.parse("2026-12-07T15:05:12+09:00"))));
    }
}
