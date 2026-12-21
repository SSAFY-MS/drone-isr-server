package com.ssafy.droneisr.common;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.droneisr.support.TestAuthConfig;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 없는 경로와 허용하지 않는 메서드가 500이 아니라 404, 405로 답하는지 (07-spec-review 22번).
 * 로그인하지 않으면 경로를 따지기 전에 401이 먼저 나가므로(B08), 로그인한 상태로 요청한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestAuthConfig.class)
class ErrorResponseApiTest {

    @Autowired MockMvc mvc;

    @Test
    void 없는_경로는_404_NOT_FOUND다() throws Exception {
        mvc.perform(get("/api/no-such-path"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"))
                .andExpect(jsonPath("$.message").value("없는 경로다: GET /api/no-such-path"));
    }

    @Test
    void 아직_없는_API로_POST해도_404다() throws Exception {
        // B03 전의 /api/heartbeat처럼 컨트롤러가 없는 경로
        mvc.perform(post("/api/no-such-path").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void 허용하지_않는_메서드는_405_METHOD_NOT_ALLOWED다() throws Exception {
        mvc.perform(delete("/api/alerts"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("METHOD_NOT_ALLOWED"));
    }
}
