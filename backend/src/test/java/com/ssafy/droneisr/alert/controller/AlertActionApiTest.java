package com.ssafy.droneisr.alert.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.droneisr.alert.domain.Alert;
import com.ssafy.droneisr.alert.repository.AlertActionRepository;
import com.ssafy.droneisr.alert.repository.AlertRepository;
import com.ssafy.droneisr.support.AlertApiTestSupport;
import com.ssafy.droneisr.support.TestAuthConfig;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/** B05 지휘관 대응: POST /api/alerts/{id}/actions (docs specs/04-api.md 2절) */
class AlertActionApiTest extends AlertApiTestSupport {

    @Autowired AlertRepository alertRepository;
    @Autowired AlertActionRepository actionRepository;

    @Test
    void 승인하면_201이고_상태와_대응_이력이_남는다() throws Exception {
        Long id = newAlert(7);

        act(id, "{\"actionType\":\"APPROVE\",\"memo\":\"감시 강화\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.actionId").isNumber())
                .andExpect(jsonPath("$.alertId").value(id))
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // 상세 조회에 상태와 이력이 보인다. operator는 요청에 없고 서버가 로그인 토큰의 이름으로 채운다
        mvc.perform(get("/api/alerts/{id}", id))
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.actions.length()").value(1))
                .andExpect(jsonPath("$.actions[0].actionType").value("APPROVE"))
                .andExpect(jsonPath("$.actions[0].operator").value(TestAuthConfig.COMMANDER_NAME))
                .andExpect(jsonPath("$.actions[0].memo").value("감시 강화"));
    }

    @Test
    void 무시하면_DISMISSED이고_memo는_없어도_된다() throws Exception {
        Long id = newAlert(7);

        act(id, "{\"actionType\":\"DISMISS\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DISMISSED"));
    }

    @Test
    void 이미_처리된_경보는_409이고_이력을_추가하지_않는다() throws Exception {
        Long id = newAlert(7);
        act(id, "{\"actionType\":\"APPROVE\"}").andExpect(status().isCreated());

        act(id, "{\"actionType\":\"DISMISS\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ALERT_ALREADY_HANDLED"));

        assertThat(actionRepository.findByAlert_IdOrderByActedAtAsc(id)).hasSize(1);
        assertThat(alertRepository.findById(id)).get().extracting(Alert::getStatus).hasToString("APPROVED");
    }

    @Test
    void 없는_경보는_404다() throws Exception {
        act(999_999L, "{\"actionType\":\"APPROVE\"}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));
    }

    @Test
    void 형식이_틀리면_400이고_상태는_그대로다() throws Exception {
        Long id = newAlert(7);

        act(id, "{\"actionType\":\"HOLD\"}").andExpect(badRequest());          // 없는 값
        act(id, "{\"memo\":\"감시\"}").andExpect(badRequest());                // actionType 없음
        act(id, "{\"actionType\":\"APPROVE\",\"memo\":\"" + "가".repeat(501) + "\"}").andExpect(badRequest());

        assertThat(actionRepository.findByAlert_IdOrderByActedAtAsc(id)).isEmpty();
    }

    // ── 보조 ───────────────────────────────────────────────

    private ResultActions act(Long id, String json) throws Exception {
        return mvc.perform(post("/api/alerts/{id}/actions", id).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    // 경보를 하나 받고 그 id를 돌려준다
    private Long newAlert(int trackId) throws Exception {
        postAlert(trackId, 142, now).andExpect(status().isCreated());
        return alertRepository.findAll().stream()
                .filter(a -> a.getTrackId() == trackId && a.getDetectedAt().equals(now))
                .findFirst().orElseThrow().getId();
    }
}
