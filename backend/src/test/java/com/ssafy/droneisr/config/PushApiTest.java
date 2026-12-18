package com.ssafy.droneisr.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.droneisr.alert.event.AlertSavedEvent;
import com.ssafy.droneisr.drone.domain.LinkEventType;
import com.ssafy.droneisr.drone.event.LinkStateChangedEvent;
import com.ssafy.droneisr.drone.service.LinkMonitor;
import com.ssafy.droneisr.support.AlertApiTestSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.support.AbstractSubscribableChannel;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * B04 실시간 푸시: 경보 저장, 두절·복구가 "커밋된 뒤에" 1번씩 /topic/...으로 나가는지 본다.
 * 푸시는 커밋 뒤에만 나가므로 이 테스트는 다른 API 테스트와 달리 트랜잭션으로 감싸지 않는다(실제로 커밋된다).
 * 그래서 테스트마다 넣은 행을 직접 지운다. 보낸 메시지는 브로커 채널 앞에서 가로채 JSON 그대로 확인한다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)   // 부모의 @Transactional(끝나면 롤백)을 끈다
class PushApiTest extends AlertApiTestSupport {

    @Autowired @Qualifier("brokerChannel") AbstractSubscribableChannel brokerChannel;
    @Autowired LinkMonitor linkMonitor;
    @Autowired ApplicationEventPublisher events;
    @Autowired TransactionTemplate transactionTemplate;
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
        linkMonitor.loadDrones();   // 앞 테스트의 메모리 상태를 지우고 지금 DB 상태로
    }

    @AfterEach
    void cleanUp() {
        brokerChannel.removeInterceptor(recorder);
        // 실제로 커밋된 행을 지워 다른 테스트에 남지 않게 한다
        jdbc.update("delete from situation_report");
        jdbc.update("delete from alert_action");
        jdbc.update("delete from alert");
        jdbc.update("delete from link_event");
        jdbc.update("update drone set link_state = 'CONNECTED', last_seen_at = null");
    }

    // ── /topic/alerts ──────────────────────────────────────

    @Test
    void 새_경보가_저장되면_topic_alerts로_1번_보낸다() throws Exception {
        postAlert(7, 142, now).andExpect(status().isCreated());

        List<JsonNode> pushed = pushedTo("/topic/alerts");
        assertThat(pushed).hasSize(1);
        JsonNode alert = pushed.get(0);
        assertThat(alert.get("alertId").asLong()).isPositive();
        assertThat(alert.get("droneId").asText()).isEqualTo("UAV-01");
        assertThat(alert.get("trackId").asInt()).isEqualTo(7);
        assertThat(alert.get("className").asText()).isEqualTo("car");
        assertThat(alert.get("confidence").asDouble()).isEqualTo(0.91);
        assertThat(alert.get("status").asText()).isEqualTo("NEW");
        assertThat(alert.get("delayed").asBoolean()).isFalse();
        assertKst(alert.get("detectedAt").asText(), now);
    }

    @Test
    void 재전송과_30초_중복은_저장하지_않으므로_보내지_않는다() throws Exception {
        postAlert(7, 142, now).andExpect(status().isCreated());
        postAlert(7, 142, now).andExpect(status().isOk());                   // 재전송
        postAlert(7, 143, clock.instant()).andExpect(status().isOk());       // 같은 표적 30초 안

        assertThat(pushedTo("/topic/alerts")).hasSize(1);
    }

    @Test
    void 대응하면_바뀐_상태를_topic_alerts로_다시_보낸다() throws Exception {
        postAlert(7, 142, now).andExpect(status().isCreated());
        long alertId = pushedTo("/topic/alerts").get(0).get("alertId").asLong();

        mvc.perform(post("/api/alerts/{id}/actions", alertId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"actionType\":\"APPROVE\"}")).andExpect(status().isCreated());
        mvc.perform(post("/api/alerts/{id}/actions", alertId).contentType(MediaType.APPLICATION_JSON)
                .content("{\"actionType\":\"DISMISS\"}")).andExpect(status().isConflict());   // 409는 보내지 않는다

        List<JsonNode> pushed = pushedTo("/topic/alerts");
        assertThat(pushed).extracting(p -> p.get("status").asText()).containsExactly("NEW", "APPROVED");
        assertThat(pushed.get(1).get("alertId").asLong()).isEqualTo(alertId);
    }

    // ── /topic/status ──────────────────────────────────────

    @Test
    void 두절과_복구가_기록되면_topic_status로_1번씩_보낸다() throws Exception {
        heartbeat().andExpect(status().isNoContent());

        clock.advance(Duration.ofMillis(3100));
        linkMonitor.check();
        linkMonitor.check();                       // 이미 두절: 다시 보내지 않는다
        clock.advance(Duration.ofSeconds(1));
        heartbeat().andExpect(status().isNoContent());   // 복구
        heartbeat().andExpect(status().isNoContent());   // 이미 연결: 다시 보내지 않는다

        List<JsonNode> pushed = pushedTo("/topic/status");
        assertThat(pushed).extracting(p -> p.get("state").asText()).containsExactly("LINK_LOST", "RECOVERED");
        assertThat(pushed.get(0).get("droneId").asText()).isEqualTo("UAV-01");
        assertKst(pushed.get(0).get("changedAt").asText(), now.plusMillis(3100));
        assertThat(pushed.get(0).has("type")).isFalse();   // 명세 이름은 state
    }

    // ── 롤백 ───────────────────────────────────────────────

    @Test
    void 트랜잭션이_롤백되면_보내지_않는다() {
        transactionTemplate.executeWithoutResult(tx -> {
            events.publishEvent(new LinkStateChangedEvent("UAV-01", LinkEventType.LINK_LOST, now));
            events.publishEvent(new AlertSavedEvent(1L, "UAV-01"));
            tx.setRollbackOnly();
        });

        assertThat(sent).isEmpty();
    }

    // ── 보조 ───────────────────────────────────────────────

    private org.springframework.test.web.servlet.ResultActions heartbeat() throws Exception {
        return mvc.perform(post("/api/heartbeat").contentType(MediaType.APPLICATION_JSON)
                .content("{\"droneId\":\"UAV-01\",\"streamOk\":true,\"fps\":14.2}"));
    }

    // 그 토픽으로 나간 메시지만 골라 JSON으로 읽는다
    private List<JsonNode> pushedTo(String destination) throws Exception {
        List<JsonNode> result = new ArrayList<>();
        for (Message<?> message : sent) {
            if (destination.equals(SimpMessageHeaderAccessor.getDestination(message.getHeaders()))) {
                result.add(objectMapper.readTree(new String((byte[]) message.getPayload(), StandardCharsets.UTF_8)));
            }
        }
        return result;
    }
}
