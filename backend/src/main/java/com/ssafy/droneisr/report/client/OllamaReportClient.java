package com.ssafy.droneisr.report.client;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.droneisr.common.time.Times;
import com.ssafy.droneisr.config.IsrProperties;

import lombok.extern.slf4j.Slf4j;

import org.springframework.stereotype.Component;

/**
 * Spring이 Ollama(/api/generate)를 직접 불러 상황 보고 문장을 만든다(07-spec-review 27번).
 * 예전에는 AI 서버 POST /api/report가 하던 일이다. 엣지(AI 서버)의 탐지 FPS를 보고 생성과 나눠 쓰지 않게 관제센터로 옮겼다.
 *
 * <p>한 건이 쓸 수 있는 전체 시간은 isr.report-timeout(15초)이다. 잘못된 문장(사실 불일치, 미완성, 빈 문장)이 나오면
 * 남은 시간이 직전 시도에 걸린 시간 이상일 때 한 번 더 쓰게 한다. 연결 실패, 시간 초과, 모델 서버 오류는 다시 하지 않는다.
 * 보고 타이머가 드론을 차례로 돌며 부르므로 동시에 한 건만 생성한다(ReportService).
 */
@Slf4j
@Component
public class OllamaReportClient implements ReportClient {

    static final int MAX_ATTEMPTS = 2;   // 같은 입력에서 같은 실수를 되풀이할 가능성이 커 그 이상은 두지 않는다
    static final int NUM_PREDICT = 80;   // 한 문장이면 충분하다. 여기서 끊기면 문장이 끝나지 않은 것이다
    private static final double TEMPERATURE = 0.2;   // 사실 서술이라 낮게 둔다
    // 모델을 메모리에 둔다. 다시 올리는 데 약 20초가 걸려 보고 제한 시간을 넘긴다
    private static final String KEEP_ALIVE = "30m";
    // 한 문장에서 끊는다. 줄바꿈 뒤에 덧붙이는 설명과 추론 꼬리표를 받지 않는다
    private static final List<String> STOP = List.of("\n", "<|im_end|>", "</think>");
    // Ollama가 꺼져 있으면 전체 제한 시간까지 기다리지 않고 바로 실패한다
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration WARM_UP_TIMEOUT = Duration.ofSeconds(120);

    private final HttpClient http;
    private final ObjectMapper objectMapper;
    private final URI generateUri;
    private final String model;
    private final Duration timeout;

    public OllamaReportClient(IsrProperties props, ObjectMapper objectMapper) {
        this.http = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
        this.objectMapper = objectMapper;
        this.generateUri = URI.create(props.ollamaBaseUrl().replaceAll("/+$", "") + "/api/generate");
        this.model = props.reportModel();
        this.timeout = props.reportTimeout();
    }

    @Override
    public ReportResponse requestReport(ReportRequest request) {
        long started = System.nanoTime();
        long deadline = started + timeout.toNanos();
        String prompt = ReportPrompt.build(request);
        String prefix = ReportPrompt.sentencePrefix(request);
        int attempt = 0;
        while (true) {
            long attemptStarted = System.nanoTime();
            long remaining = deadline - attemptStarted;
            if (remaining <= 0) {
                throw new ReportFailedException("보고 생성이 " + timeout.toSeconds() + "초를 넘겼다");
            }
            attempt++;
            try {
                String summary = writeOnce(request, prompt, prefix, Duration.ofNanos(remaining));
                int latencyMs = (int) Duration.ofNanos(System.nanoTime() - started).toMillis();
                return new ReportResponse(summary, model, latencyMs);
            } catch (WrongSentenceException e) {
                long spent = System.nanoTime() - attemptStarted;
                if (attempt >= MAX_ATTEMPTS || deadline - System.nanoTime() < spent) {
                    throw e;
                }
                log.info("보고 문장을 다시 쓴다({}/{}): {}", attempt + 1, MAX_ATTEMPTS, e.getMessage());
            }
        }
    }

    private String writeOnce(ReportRequest request, String prompt, String prefix, Duration remaining) {
        String summary = ReportPrompt.clean(prefix + ask(prompt, remaining));
        summary = ReportPrompt.normalizeOrder(request, summary);
        if (!ReportPrompt.factsPreserved(request, summary)) {
            // 틀린 사실을 지휘관에게 보내지 않는다
            throw new WrongSentenceException("보고 문장이 입력 사실과 다르다: " + summary);
        }
        return summary;
    }

    /** 프롬프트 뒤에 이어지는 글(문장의 나머지)을 돌려준다. */
    private String ask(String prompt, Duration remaining) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("prompt", prompt);
        body.put("raw", true);   // 대화 형식을 직접 조립했으므로 Ollama가 다시 씌우지 않게 한다
        body.put("stream", false);
        body.put("keep_alive", KEEP_ALIVE);
        body.put("options", Map.of("temperature", TEMPERATURE, "num_predict", NUM_PREDICT, "stop", STOP));

        // stream이 false라 응답이 한 번에 오므로 요청 제한 시간이 곧 생성 시간 제한이다
        HttpResponse<String> response = post(body, remaining);
        if (response.statusCode() != 200) {
            throw new ReportFailedException("Ollama가 HTTP " + response.statusCode() + "로 답했다: " + abbreviate(response.body()));
        }
        JsonNode payload;
        try {
            payload = objectMapper.readTree(response.body());
        } catch (JsonProcessingException e) {
            throw new ReportFailedException("Ollama 응답 형식이 예상과 다르다", e);
        }
        JsonNode content = payload.get("response");
        if (content == null || !content.isTextual()) {
            throw new ReportFailedException("Ollama 응답 형식이 예상과 다르다");
        }
        if ("length".equals(payload.path("done_reason").asText())) {
            throw new WrongSentenceException("보고 문장이 " + NUM_PREDICT + "토큰 안에 끝나지 않았다");
        }
        String completion = ReportPrompt.clean(content.asText());
        if (completion.isEmpty()) {
            throw new WrongSentenceException("Ollama가 빈 문장을 돌려주었다");
        }
        return completion;
    }

    /**
     * 모델을 메모리에 올리고 보고와 같은 형태의 프롬프트로 한 번 생성해 둔다(ReportModelWarmUp이 앱 시작 직후 부른다).
     * 빈 프롬프트로 올리기만 하면 첫 생성이 따로 느리다. 2026-12-22 실제 Ollama 0.40.25에서 올린 직후 첫 생성 18.2초,
     * 다음부터 0.35초였고, 빈 프롬프트로만 미리 올린 상태에서 첫 보고가 15초를 넘겨 FAILED가 됐다.
     * 실패해도 예외를 내지 않는다. 보고는 부가 기능이라 서버 시작을 막지 않는다.
     */
    public boolean warmUp() {
        ReportRequest sample = new ReportRequest("UAV-00",
                List.of(new ReportRequest.Item(0, "car", 0.9, OffsetDateTime.now(Times.KST))));
        long started = System.nanoTime();
        try {
            ask(ReportPrompt.build(sample), WARM_UP_TIMEOUT);
        } catch (WrongSentenceException e) {
            // 문장이 비거나 끝나지 않았어도 생성은 한 번 돌았다. 미리 올리기의 목적은 이룬 것이다
        } catch (ReportFailedException e) {
            log.warn("보고 모델을 미리 올리지 못했다: {}", e.getMessage());
            return false;
        }
        log.info("보고 모델을 메모리에 올리고 한 번 생성해 두었다: {} ({}ms)", model,
                Duration.ofNanos(System.nanoTime() - started).toMillis());
        return true;
    }

    private HttpResponse<String> post(Map<String, Object> body, Duration requestTimeout) {
        String json;
        try {
            json = objectMapper.writeValueAsString(body);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException(e);
        }
        HttpRequest httpRequest = HttpRequest.newBuilder(generateUri)
                .timeout(requestTimeout)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))   // Content-Length를 붙여 보낸다
                .build();
        try {
            return http.send(httpRequest, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpConnectTimeoutException e) {
            // Windows에서는 닫힌 포트에 접속하면 거절이 아니라 접속 시간 초과로 끝난다. 생성이 느린 것과 구분한다
            throw new ReportFailedException("Ollama에 연결하지 못했다(접속 시간 초과)", e);
        } catch (HttpTimeoutException e) {
            throw new ReportFailedException("보고 생성이 " + timeout.toSeconds() + "초를 넘겼다", e);
        } catch (IOException e) {
            throw new ReportFailedException("Ollama에 연결하지 못했다: " + e, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ReportFailedException("보고 생성이 중단되었다", e);
        }
    }

    private static String abbreviate(String text) {
        return text == null ? "" : text.length() <= 200 ? text : text.substring(0, 200);
    }

    // 모델이 쓴 문장이 잘못된 경우. 다시 쓰게 하면 나아질 수 있어 남은 시간 안에서 한 번 더 시도한다
    static class WrongSentenceException extends ReportFailedException {
        WrongSentenceException(String message) {
            super(message);
        }
    }
}
