package com.ssafy.droneisr.alert.controller;

import static org.hamcrest.Matchers.endsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.droneisr.alert.repository.AlertRepository;
import com.ssafy.droneisr.support.AlertApiTestSupport;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

/** GET /api/alerts, GET /api/alerts/{id}: 응답 형식은 docs specs/04-api.md 2절. */
class AlertQueryApiTest extends AlertApiTestSupport {

    @Autowired AlertRepository alertRepository;

    @Test
    void 목록은_탐지_시각_최신순이고_시간에_KST_오프셋이_붙는다() throws Exception {
        postAlert(1, 10, now.minusSeconds(20)).andExpect(status().isCreated());
        postAlert(2, 11, now.minusSeconds(10)).andExpect(status().isCreated());
        postAlert(3, 12, now.minusSeconds(30)).andExpect(status().isCreated());

        mvc.perform(get("/api/alerts").param("droneId", "UAV-01").param("status", "NEW"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].trackId").value(2))
                .andExpect(jsonPath("$.content[1].trackId").value(1))
                .andExpect(jsonPath("$.content[2].trackId").value(3))
                .andExpect(jsonPath("$.content[0].detectedAt").value(endsWith("+09:00")))
                .andExpect(jsonPath("$.content[0].reportStatus").value("PENDING"));
    }

    @Test
    void 기간_필터는_양_끝을_포함한다() throws Exception {
        postAlert(1, 10, now.minusSeconds(20)).andExpect(status().isCreated());
        postAlert(2, 11, now.minusSeconds(10)).andExpect(status().isCreated());

        mvc.perform(get("/api/alerts").param("from", kst(now.minusSeconds(10))))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].trackId").value(2));
    }

    @Test
    void 잘못된_상태_필터는_400이다() throws Exception {
        mvc.perform(get("/api/alerts").param("status", "WRONG"))
                .andExpect(badRequest());
    }

    @Test
    void 상세는_bbox_배열과_보고서와_대응_이력을_돌려준다() throws Exception {
        postAlert(7, 142, now).andExpect(status().isCreated());
        Long id = alertRepository.findAll().get(0).getId();

        mvc.perform(get("/api/alerts/{id}", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alertId").value(id))
                .andExpect(jsonPath("$.bbox[2]").value(64))
                .andExpect(jsonPath("$.frameId").value(142))
                .andExpect(jsonPath("$.receivedAt").value(endsWith("+09:00")))
                .andExpect(jsonPath("$.report.status").value("PENDING"))
                .andExpect(jsonPath("$.actions").isEmpty());
    }

    @Test
    void 없는_경보_상세는_404_ALERT_NOT_FOUND다() throws Exception {
        mvc.perform(get("/api/alerts/{id}", 999_999))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ALERT_NOT_FOUND"));
    }
}
