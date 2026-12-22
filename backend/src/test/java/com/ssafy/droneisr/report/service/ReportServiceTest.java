package com.ssafy.droneisr.report.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.droneisr.report.client.ReportClient;
import com.ssafy.droneisr.report.client.ReportFailedException;
import com.ssafy.droneisr.report.client.ReportRequest;
import com.ssafy.droneisr.report.client.ReportResponse;
import com.ssafy.droneisr.support.AlertApiTestSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.support.AbstractSubscribableChannel;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * B06 상황 보고 연동(04-api 3절, 5절, 07-spec-review 17·18·24번).
 * 문장 생성(Ollama)은 가짜(ReportClient 목)로 바꾸고, 경보는 실제 API로 넣는다. 결과 저장 뒤 커밋돼야 푸시가 나가므로
 * PushApiTest처럼 트랜잭션으로 감싸지 않고, 테스트마다 넣은 행을 직접 지운다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class ReportServiceTest extends AlertApiTestSupport {

    @MockitoBean ReportClient reportClient;
    @Autowired ReportService reportService;
    @Autowired @Qualifier("brokerChannel") AbstractSubscribableChannel brokerChannel;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper objectMapper;

    private final List<Message<?>> sent = new ArrayList<>();
    private final ChannelInterceptor recorder = new ChannelInterceptor() {
        @Override
        public Message<?> preSend(Message<?> message, MessageChannel channel) {
            sent.add(message);
            return message;
        }
    };

    @BeforeEach
    void listen() {
        brokerChannel.addInterceptor(recorder);
    }

    @AfterEach
    void cleanUp() {
        brokerChannel.removeInterceptor(recorder);
        jdbc.update("delete from situation_report");
        jdbc.update("delete from alert_action");
        jdbc.update("delete from alert");
        jdbc.update("delete from drone where drone_id <> 'UAV-01'");
    }

    @Test
    void 성공하면_모은_보고서_전부를_같은_문장으로_DONE_저장하고_한_번_푸시한다() throws Exception {
        postAlert(1, 101, now.minusSeconds(3)).andExpect(status().isCreated());
        postAlert(2, 102, now.minusSeconds(1)).andExpect(status().isCreated());
        postAlert(3, 103, now.minusSeconds(2)).andExpect(status().isCreated());
        when(reportClient.requestReport(any())).thenReturn(new ReportResponse("차량 3대가 새로 포착되었다.", "qwen3:4b", 1340));

        reportService.runOnce();

        ArgumentCaptor<ReportRequest> captor = ArgumentCaptor.forClass(ReportRequest.class);
        verify(reportClient, times(1)).requestReport(captor.capture());
        ReportRequest request = captor.getValue();
        assertThat(request.droneId()).isEqualTo("UAV-01");
        assertThat(request.alerts()).extracting(ReportRequest.Item::trackId).containsExactly(2, 3, 1);   // 탐지 시각 최신순
        assertThat(request.alerts().get(0).className()).isEqualTo("car");
        assertThat(request.alerts().get(0).detectedAt().getOffset()).isEqualTo(KST);
        assertThat(request.alerts().get(0).detectedAt().toInstant()).isEqualTo(now.minusSeconds(1));

        assertThat(reports()).allSatisfy(r -> {
            assertThat(r.get("status")).isEqualTo("DONE");
            assertThat(r.get("summary")).isEqualTo("차량 3대가 새로 포착되었다.");
            assertThat(((Number) r.get("latency_ms")).intValue()).isEqualTo(1340);
        }).hasSize(3);

        List<JsonNode> pushed = pushedTo("/topic/reports");
        assertThat(pushed).hasSize(1);
        JsonNode msg = pushed.get(0);
        assertThat(msg.get("droneId").asText()).isEqualTo("UAV-01");
        assertThat(msg.get("status").asText()).isEqualTo("DONE");
        assertThat(msg.get("summary").asText()).isEqualTo("차량 3대가 새로 포착되었다.");
        assertThat(msg.get("alertIds")).hasSize(3);
        assertThat(alertIds(msg)).containsExactlyInAnyOrderElementsOf(allAlertIds());
    }

    @Test
    void 요청에는_최신_50건만_넣고_문장은_모은_보고서_전부에_저장한다() throws Exception {
        for (int i = 0; i < 52; i++) {
            postAlert(100 + i, 1000 + i, now.minusSeconds(60).plusMillis(i * 100L)).andExpect(status().isCreated());
        }
        when(reportClient.requestReport(any())).thenReturn(new ReportResponse("차량 50대", "qwen3:4b", 900));

        reportService.runOnce();

        ArgumentCaptor<ReportRequest> captor = ArgumentCaptor.forClass(ReportRequest.class);
        verify(reportClient).requestReport(captor.capture());
        assertThat(captor.getValue().alerts()).hasSize(50);
        assertThat(captor.getValue().alerts().get(0).trackId()).isEqualTo(151);   // 가장 최근
        assertThat(captor.getValue().alerts().get(49).trackId()).isEqualTo(102);  // 가장 오래된 2건(100, 101)은 빠진다
        assertThat(reports()).hasSize(52).allSatisfy(r -> assertThat(r.get("status")).isEqualTo("DONE"));
        assertThat(pushedTo("/topic/reports").get(0).get("alertIds")).hasSize(52);
    }

    @Test
    void 실패하면_모은_보고서_전부를_FAILED로_두고_다시_요청하지_않는다() throws Exception {
        postAlert(1, 101, now).andExpect(status().isCreated());
        postAlert(2, 102, now).andExpect(status().isCreated());
        when(reportClient.requestReport(any())).thenThrow(new ReportFailedException("보고 생성이 15초를 넘겼다"));

        reportService.runOnce();
        reportService.runOnce();   // PENDING이 없으므로 다시 부르지 않는다

        verify(reportClient, times(1)).requestReport(any());
        assertThat(reports()).hasSize(2).allSatisfy(r -> {
            assertThat(r.get("status")).isEqualTo("FAILED");
            assertThat(r.get("summary")).isNull();
            assertThat(r.get("latency_ms")).isNull();
        });
        List<JsonNode> pushed = pushedTo("/topic/reports");
        assertThat(pushed).hasSize(1);
        assertThat(pushed.get(0).get("status").asText()).isEqualTo("FAILED");
        assertThat(pushed.get(0).get("summary").isNull()).isTrue();
        assertThat(pushed.get(0).get("alertIds")).hasSize(2);
    }

    @Test
    void PENDING_보고서가_없으면_부르지도_푸시하지도_않는다() {
        reportService.runOnce();

        verify(reportClient, never()).requestReport(any());
        assertThat(pushedTo("/topic/reports")).isEmpty();
    }

    @Test
    void 호출하는_동안_저장된_경보는_이번_보고서에_넣지_않고_다음_호출로_보낸다() throws Exception {
        postAlert(1, 101, now).andExpect(status().isCreated());
        when(reportClient.requestReport(any()))
                .thenAnswer(inv -> {
                    clock.advance(Duration.ofSeconds(1));
                    postAlert(2, 102, clock.instant()).andExpect(status().isCreated());   // 응답을 기다리는 사이에 도착
                    return new ReportResponse("첫 문장", "qwen3:4b", 500);
                })
                .thenReturn(new ReportResponse("둘째 문장", "qwen3:4b", 600));

        reportService.runOnce();
        assertThat(reports()).extracting(r -> r.get("status")).containsExactlyInAnyOrder("DONE", "PENDING");

        reportService.runOnce();

        ArgumentCaptor<ReportRequest> captor = ArgumentCaptor.forClass(ReportRequest.class);
        verify(reportClient, times(2)).requestReport(captor.capture());
        assertThat(captor.getAllValues().get(1).alerts()).extracting(ReportRequest.Item::trackId).containsExactly(2);
        assertThat(reports()).extracting(r -> r.get("summary")).containsExactlyInAnyOrder("첫 문장", "둘째 문장");
        assertThat(pushedTo("/topic/reports")).hasSize(2);
    }

    @Test
    void 한_드론에서_예상하지_못한_오류가_나도_다음_드론은_처리한다() throws Exception {
        jdbc.update("insert into drone (drone_id, name, link_state) values ('UAV-02', 'UAV-02', 'CONNECTED')");
        postAlert(1, 101, now).andExpect(status().isCreated());
        postRaw(body("UAV-02", 1, 101, now)).andExpect(status().isCreated());
        when(reportClient.requestReport(any())).thenAnswer(inv -> {
            ReportRequest req = inv.getArgument(0);
            if (req.droneId().equals("UAV-01")) {
                throw new IllegalStateException("예상하지 못한 오류");
            }
            return new ReportResponse("UAV-02 문장", "qwen3:4b", 700);
        });

        reportService.runOnce();

        verify(reportClient, times(2)).requestReport(any());   // 드론 ID 순서: UAV-01 → UAV-02
        List<JsonNode> pushed = pushedTo("/topic/reports");
        assertThat(pushed).hasSize(1);
        assertThat(pushed.get(0).get("droneId").asText()).isEqualTo("UAV-02");
        assertThat(jdbc.queryForList("""
                select r.status from situation_report r join alert a on a.id = r.alert_id where a.drone_id = 'UAV-01'
                """, String.class)).containsExactly("PENDING");   // 다음 바퀴에 다시 시도된다
    }

    // ── 보조 ───────────────────────────────────────────────

    private List<Map<String, Object>> reports() {
        return jdbc.queryForList("select status, summary, latency_ms from situation_report");
    }

    private List<Long> allAlertIds() {
        return jdbc.queryForList("select id from alert", Long.class);
    }

    private static List<Long> alertIds(JsonNode msg) {
        List<Long> ids = new ArrayList<>();
        msg.get("alertIds").forEach(n -> ids.add(n.asLong()));
        return ids;
    }

    private List<JsonNode> pushedTo(String destination) {
        List<JsonNode> result = new ArrayList<>();
        for (Message<?> message : sent) {
            if (destination.equals(SimpMessageHeaderAccessor.getDestination(message.getHeaders()))) {
                try {
                    result.add(objectMapper.readTree(new String((byte[]) message.getPayload(), StandardCharsets.UTF_8)));
                } catch (java.io.IOException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        return result;
    }
}
