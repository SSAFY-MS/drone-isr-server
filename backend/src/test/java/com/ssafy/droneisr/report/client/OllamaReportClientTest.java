package com.ssafy.droneisr.report.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import com.ssafy.droneisr.config.IsrProperties;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * Spring → Ollama /api/generate 직접 호출(07-spec-review 27번). JDK 내장 서버를 가짜 Ollama로 띄운다.
 * 잘못된 문장만 한 번 다시 쓰고, 연결 실패, 오류 응답, 시간 초과는 바로 ReportFailedException이다.
 */
class OllamaReportClientTest {

    private static final String PREFIX = "15시 05분 UAV-01 구역에서 ";
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final List<JsonNode> received = new CopyOnWriteArrayList<>();
    private final Deque<Reply> replies = new ArrayDeque<>();
    private HttpServer server;

    record Reply(int status, String body, long delayMs) {
    }

    @AfterEach
    void stop() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void 문장의_뒷부분을_받아_앞부분과_이어_돌려주고_raw_프롬프트로_요청한다() throws IOException {
        start(ok("차량 2대, 보행자 1명이 새로 포착되었다."));

        ReportResponse res = client(Duration.ofSeconds(5)).requestReport(ReportPromptTest.request(List.of("car", "pedestrian", "car")));

        assertThat(res.summary()).isEqualTo(PREFIX + "차량 2대, 보행자 1명이 새로 포착되었다.");
        assertThat(res.model()).isEqualTo("qwen3:4b");
        assertThat(res.latencyMs()).isNotNull().isGreaterThanOrEqualTo(0);
        JsonNode body = received.get(0);
        assertThat(body.get("model").asText()).isEqualTo("qwen3:4b");
        assertThat(body.get("raw").asBoolean()).isTrue();
        assertThat(body.get("stream").asBoolean()).isFalse();
        assertThat(body.get("prompt").asText()).endsWith(PREFIX).contains("새로 포착된 표적: 차량 2대, 보행자 1명");
        assertThat(body.at("/options/num_predict").asInt()).isEqualTo(OllamaReportClient.NUM_PREDICT);
        assertThat(body.at("/options/stop/0").asText()).isEqualTo("\n");
    }

    @Test
    void 개수를_앞에_쓴_문장은_다시_쓰지_않고_어순을_고친다() throws IOException {
        start(ok("2대 차량이 새로 포착되었다."));

        ReportResponse res = client(Duration.ofSeconds(5)).requestReport(ReportPromptTest.request(List.of("car", "car")));

        assertThat(res.summary()).isEqualTo(PREFIX + "차량 2대가 새로 포착되었다.");
        assertThat(received).hasSize(1);
    }

    @Test
    void 사실이_틀린_문장은_한_번_다시_쓴다() throws IOException {
        start(ok("차량 3대가 새로 포착되었다."), ok("차량 2대가 새로 포착되었다."));

        ReportResponse res = client(Duration.ofSeconds(5)).requestReport(ReportPromptTest.request(List.of("car", "car")));

        assertThat(res.summary()).isEqualTo(PREFIX + "차량 2대가 새로 포착되었다.");
        assertThat(received).hasSize(2);
    }

    @Test
    void 끝나지_않은_문장도_다시_쓰고_두_번_틀리면_실패다() throws IOException {
        start(new Reply(200, "{\"response\":\"차량\",\"done_reason\":\"length\"}", 0), ok("차량 9대가 새로 포착되었다."));

        assertThatThrownBy(() -> client(Duration.ofSeconds(5)).requestReport(ReportPromptTest.request(List.of("car"))))
                .isInstanceOf(ReportFailedException.class)
                .hasMessageContaining("입력 사실과 다르다");
        assertThat(received).hasSize(OllamaReportClient.MAX_ATTEMPTS);
    }

    @Test
    void Ollama의_오류_응답은_다시_하지_않고_실패다() throws IOException {
        start(new Reply(500, "{\"error\":\"model not found\"}", 0), ok("차량 1대가 새로 포착되었다."));

        assertThatThrownBy(() -> client(Duration.ofSeconds(5)).requestReport(ReportPromptTest.request(List.of("car"))))
                .isInstanceOf(ReportFailedException.class)
                .hasMessageContaining("500")
                .hasMessageContaining("model not found");
        assertThat(received).hasSize(1);
    }

    @Test
    void 제한_시간을_넘기면_실패다() throws IOException {
        start(new Reply(200, "{\"response\":\"차량 1대가 새로 포착되었다.\",\"done_reason\":\"stop\"}", 1500));

        assertThatThrownBy(() -> client(Duration.ofMillis(300)).requestReport(ReportPromptTest.request(List.of("car"))))
                .isInstanceOf(ReportFailedException.class)
                .hasMessageContaining("넘겼다");
    }

    @Test
    void Ollama가_꺼져_있으면_실패하고_미리_올리기는_예외를_내지_않는다() throws IOException {
        int port;
        try (ServerSocket s = new ServerSocket(0)) {
            port = s.getLocalPort();   // 비어 있는 포트를 얻고 닫는다
        }
        OllamaReportClient client = new OllamaReportClient(props("http://127.0.0.1:" + port, Duration.ofSeconds(3)), objectMapper);

        assertThatThrownBy(() -> client.requestReport(ReportPromptTest.request(List.of("car"))))
                .isInstanceOf(ReportFailedException.class);
        assertThat(client.warmUp()).isFalse();
    }

    @Test
    void 미리_올리기는_보고와_같은_형태의_프롬프트로_한_번_생성한다() throws IOException {
        // 올리기만 하면 첫 생성이 따로 느려 첫 보고가 제한 시간을 넘긴다(실제 Ollama에서 18.2초)
        start(ok("차량 1대가 새로 포착되었다."));

        assertThat(client(Duration.ofSeconds(5)).warmUp()).isTrue();
        assertThat(received).hasSize(1);
        assertThat(received.get(0).get("raw").asBoolean()).isTrue();
        assertThat(received.get(0).get("prompt").asText()).contains("새로 포착된 표적: 차량 1대").endsWith("UAV-00 구역에서 ");
        assertThat(received.get(0).get("keep_alive").asText()).isEqualTo("30m");
    }

    @Test
    void 미리_올리기에서_문장이_비어도_생성은_돌았으므로_성공이다() throws IOException {
        start(new Reply(200, "{\"response\":\"\",\"done_reason\":\"stop\"}", 0));

        assertThat(client(Duration.ofSeconds(5)).warmUp()).isTrue();
    }

    @Test
    void 미리_올리기에서_Ollama가_오류를_내면_실패를_알린다() throws IOException {
        start(new Reply(404, "{\"error\":\"model not found\"}", 0));

        assertThat(client(Duration.ofSeconds(5)).warmUp()).isFalse();
    }

    // ── 보조 ───────────────────────────────────────────────

    private static Reply ok(String completion) {
        return new Reply(200, "{\"response\":\"" + completion + "\",\"done_reason\":\"stop\"}", 0);
    }

    private void start(Reply... queued) throws IOException {
        replies.addAll(List.of(queued));
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/generate", exchange -> {
            received.add(objectMapper.readTree(exchange.getRequestBody().readAllBytes()));
            Reply reply = replies.size() > 1 ? replies.poll() : replies.peek();
            try {
                Thread.sleep(reply.delayMs());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            try {
                exchange.sendResponseHeaders(reply.status(), bytes.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(bytes);
                }
            } catch (IOException ignored) {
                // 제한 시간 시험에서는 클라이언트가 먼저 끊는다
            }
        });
        server.start();
    }

    private OllamaReportClient client(Duration timeout) {
        return new OllamaReportClient(props("http://127.0.0.1:" + server.getAddress().getPort() + "/", timeout), objectMapper);
    }

    private static IsrProperties props(String ollamaBaseUrl, Duration timeout) {
        return new IsrProperties(Duration.ofSeconds(3), Duration.ofSeconds(30), Duration.ofSeconds(5),
                timeout, Duration.ofSeconds(10), 50, ollamaBaseUrl, "qwen3:4b", 4, List.of("UAV-01"));
    }
}
