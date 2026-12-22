package com.ssafy.droneisr.ai.client;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpConnectTimeoutException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.droneisr.config.IsrProperties;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * AI 질의(F1310)를 Ollama /api/generate로 보낸다. 모델과 주소는 상황 보고와 같다(isr.ollama-base-url, isr.report-model).
 * 상황 보고(OllamaReportClient)처럼 대화 형식(ChatML)을 직접 조립하고 빈 추론 블록을 미리 넣는다.
 * qwen3:4b가 대화 API에서 think:false로도 추론문을 본문에 섞어 내기 때문이다.
 */
@Component
public class OllamaChatClient implements AiChatClient {

    private static final int NUM_PREDICT = 400;      // 몇 문장의 답. 넘으면 끊긴 채로 돌려준다
    private static final int NUM_CTX = 8192;         // 자료(경보 30건, 회원 목록 등)가 기본 문맥 길이를 넘지 않게
    private static final double TEMPERATURE = 0.3;
    private static final String KEEP_ALIVE = "30m";  // 상황 보고와 같은 모델이라 함께 메모리에 둔다
    private static final List<String> STOP = List.of("<|im_end|>", "<|im_start|>");
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(2);
    private static final String ANSWER_START = "<|im_start|>assistant\n<think>\n\n</think>\n\n";
    private static final Pattern THINK_BLOCK = Pattern.compile("<think>.*?</think>", Pattern.DOTALL);

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT).build();
    private final ObjectMapper objectMapper;
    private final URI generateUri;
    private final String model;
    private final Duration timeout;

    public OllamaChatClient(IsrProperties props, ObjectMapper objectMapper,
                            @Value("${isr.ai-query-timeout:40s}") Duration timeout) {
        this.objectMapper = objectMapper;
        this.generateUri = URI.create(props.ollamaBaseUrl().replaceAll("/+$", "") + "/api/generate");
        this.model = props.reportModel();
        this.timeout = timeout;
    }

    @Override
    public String model() {
        return model;
    }

    @Override
    public String answer(String system, String context, String question) {
        String prompt = turn("system", system)
                + turn("user", "[자료]\n" + context + "\n[자료 끝]\n\n[질문]\n" + question)
                + ANSWER_START;
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", model);
        body.put("prompt", prompt);
        body.put("raw", true);
        body.put("stream", false);
        body.put("keep_alive", KEEP_ALIVE);
        body.put("options", Map.of("temperature", TEMPERATURE, "num_predict", NUM_PREDICT, "num_ctx", NUM_CTX, "stop", STOP));

        HttpResponse<String> response = post(body);
        if (response.statusCode() != 200) {
            throw new AiChatFailedException("Ollama가 HTTP " + response.statusCode() + "로 답했다");
        }
        try {
            JsonNode content = objectMapper.readTree(response.body()).get("response");
            if (content == null || !content.isTextual()) {
                throw new AiChatFailedException("Ollama 응답 형식이 예상과 다르다");
            }
            String answer = clean(content.asText());
            if (answer.isEmpty()) {
                throw new AiChatFailedException("Ollama가 빈 답을 돌려주었다");
            }
            return answer;
        } catch (JsonProcessingException e) {
            throw new AiChatFailedException("Ollama 응답 형식이 예상과 다르다", e);
        }
    }

    /**
     * 답만 남긴다. 빈 추론 블록을 미리 넣어도 qwen3:4b는 추론을 쓰고 "</think>"로 닫은 뒤 답을 다시 쓰는 일이 있다
     * (2026-12-22 실제 질의 4건 중 4건). 그때는 마지막 "</think>" 뒤만 답으로 본다.
     */
    static String clean(String text) {
        String stripped = THINK_BLOCK.matcher(text).replaceAll("");
        int close = stripped.lastIndexOf("</think>");
        if (close >= 0) {
            stripped = stripped.substring(close + "</think>".length());
        }
        return stripped.strip();
    }

    private static String turn(String role, String content) {
        return "<|im_start|>" + role + "\n" + content + "<|im_end|>\n";
    }

    private HttpResponse<String> post(Map<String, Object> body) {
        try {
            HttpRequest request = HttpRequest.newBuilder(generateUri)
                    .timeout(timeout)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body), StandardCharsets.UTF_8))
                    .build();
            return http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpConnectTimeoutException e) {
            throw new AiChatFailedException("Ollama에 연결하지 못했다(접속 시간 초과)", e);
        } catch (HttpTimeoutException e) {
            throw new AiChatFailedException("AI 응답이 " + timeout.toSeconds() + "초를 넘겼다", e);
        } catch (IOException e) {
            throw new AiChatFailedException("Ollama에 연결하지 못했다: " + e, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new AiChatFailedException("AI 질의가 중단되었다", e);
        }
    }
}
