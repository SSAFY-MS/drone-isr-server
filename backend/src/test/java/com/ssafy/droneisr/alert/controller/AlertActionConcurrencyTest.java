package com.ssafy.droneisr.alert.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.ssafy.droneisr.alert.repository.AlertActionRepository;
import com.ssafy.droneisr.alert.repository.AlertRepository;
import com.ssafy.droneisr.support.AlertApiTestSupport;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * 두 지휘관이 같은 경보를 동시에 눌러도 한 명만 성공하고 이력은 1건인지 본다(행 잠금).
 * 두 요청이 각자 커밋해야 하므로 트랜잭션으로 감싸지 않고, 끝나면 넣은 행을 직접 지운다.
 */
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class AlertActionConcurrencyTest extends AlertApiTestSupport {

    @Autowired AlertRepository alertRepository;
    @Autowired AlertActionRepository actionRepository;
    @Autowired JdbcTemplate jdbc;

    @AfterEach
    void cleanUp() {
        jdbc.update("delete from situation_report");
        jdbc.update("delete from alert_action");
        jdbc.update("delete from alert");
    }

    @Test
    void 동시에_대응해도_한_명만_성공하고_이력은_1건이다() throws Exception {
        postAlert(7, 142, now).andExpect(status().isCreated());
        Long id = alertRepository.findAll().get(0).getId();

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> results = List.of(
                    pool.submit(() -> { start.await(); return act(id, "APPROVE"); }),
                    pool.submit(() -> { start.await(); return act(id, "DISMISS"); }));
            start.countDown();   // 두 요청을 같이 출발시킨다

            assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(201, 409);
        } finally {
            pool.shutdown();
        }
        assertThat(actionRepository.findByAlert_IdOrderByActedAtAsc(id)).hasSize(1);
    }

    private int act(Long id, String actionType) throws Exception {
        return mvc.perform(post("/api/alerts/{id}/actions", id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actionType\":\"" + actionType + "\"}"))
                .andReturn().getResponse().getStatus();
    }
}
