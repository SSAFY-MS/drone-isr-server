package com.ssafy.droneisr.auth.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * B08 로그인 API. 다른 API 테스트와 달리 기본 토큰(TestAuthConfig)을 붙이지 않고,
 * 실제로 로그인해서 받은 토큰으로 요청한다. 계정은 기동할 때 application.yml 기본값으로 만든 지휘관이다(MemberSeeder).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthApiTest {

    @Autowired MockMvc mvc;

    @Test
    void 로그인하면_토큰을_주고_그_토큰으로_누구인지_확인된다() throws Exception {
        String token = login();

        mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("commander"))
                .andExpect(jsonPath("$.name").value("지휘관A"))
                .andExpect(jsonPath("$.role").value("COMMANDER"));
    }

    @Test
    void 비밀번호나_아이디가_틀리면_401이다() throws Exception {
        postLogin("commander", "wrong").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        postLogin("nobody", "commander1234").andExpect(status().isUnauthorized());
    }

    @Test
    void 아이디나_비밀번호가_비어_있으면_400이다() throws Exception {
        postLogin("", "commander1234").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void 로그아웃은_204다() throws Exception {
        mvc.perform(post("/api/auth/logout").header("Authorization", "Bearer " + login()))
                .andExpect(status().isNoContent());
    }

    @Test
    void 토큰_없이_me를_부르면_401이다() throws Exception {
        mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    }

    // ── 보조 ───────────────────────────────────────────────

    private String login() throws Exception {
        String body = postLogin("commander", "commander1234").andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("commander"))
                .andExpect(jsonPath("$.name").value("지휘관A"))
                .andExpect(jsonPath("$.role").value("COMMANDER"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private ResultActions postLogin(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)));
    }
}
