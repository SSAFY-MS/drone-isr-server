package com.ssafy.droneisr.member.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 관리 API(F1305~F1308). 관리자만 부르고, 본인은 /api/auth/me로 권한만 본다.
 * 토큰은 실제 로그인으로 받는다(권한과 탈퇴 여부를 요청마다 DB에서 보는지까지 확인하려고).
 * 계정은 기동할 때 만든 admin(관리자)과 commander(지휘관)이다. 테스트마다 되돌린다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class MemberApiTest {

    @Autowired MockMvc mvc;

    private String admin;

    @BeforeEach
    void setUp() throws Exception {
        admin = login("admin", "admin1234");
    }

    @Test
    void 지휘관은_회원_관리_API를_부를_수_없다_403() throws Exception {
        String commander = login("commander", "commander1234");

        mvc.perform(get("/api/members").header("Authorization", bearer(commander)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(post("/api/members").header("Authorization", bearer(commander))
                        .contentType(MediaType.APPLICATION_JSON).content(createJson("newbie", "COMMANDER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void 본인은_me로_자기_아이디_이름_권한만_본다() throws Exception {
        mvc.perform(get("/api/auth/me").header("Authorization", bearer(login("commander", "commander1234"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("commander"))
                .andExpect(jsonPath("$.role").value("COMMANDER"))
                .andExpect(jsonPath("$.status").doesNotExist());
    }

    @Test
    void 관리자는_목록과_상세를_보고_비밀번호는_나오지_않는다() throws Exception {
        mvc.perform(get("/api/members").header("Authorization", bearer(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.username == 'admin')].role").value("ADMIN"))
                .andExpect(jsonPath("$[?(@.username == 'commander')].role").value("COMMANDER"))
                .andExpect(jsonPath("$[0].passwordHash").doesNotExist())
                .andExpect(jsonPath("$[0].password").doesNotExist());

        mvc.perform(get("/api/members/999999").header("Authorization", bearer(admin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEMBER_NOT_FOUND"));
    }

    @Test
    void 가입_처리하면_201이고_그_계정으로_로그인된다() throws Exception {
        long id = create("newbie", "COMMANDER")
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.username").value("newbie"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.createdAt").value(org.hamcrest.Matchers.endsWith("+09:00")))
                .andReturn().getResponse().getContentAsString().transform(b -> ((Number) JsonPath.read(b, "$.id")).longValue());

        mvc.perform(get("/api/members/" + id).header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("신규 지휘관"));
        mvc.perform(get("/api/auth/me").header("Authorization", bearer(login("newbie", "newbie-pass1"))))
                .andExpect(jsonPath("$.role").value("COMMANDER"));
    }

    @Test
    void 아이디가_겹치면_409_형식이_틀리면_400() throws Exception {
        create("commander", "COMMANDER").andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("USERNAME_TAKEN"));
        create("AB", "COMMANDER").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(post("/api/members").header("Authorization", bearer(admin)).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"shortpw\",\"password\":\"123\",\"name\":\"x\",\"role\":\"COMMANDER\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 이름_권한_비밀번호를_바꾸면_바로_반영된다() throws Exception {
        long id = createdId("editme", "COMMANDER");
        String before = login("editme", "newbie-pass1");

        patchMember(id, "{\"name\":\"바뀐 이름\",\"role\":\"ADMIN\",\"password\":\"changed-pass1\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("바뀐 이름"))
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.username").value("editme"));

        // 이미 받은 토큰도 권한이 바로 바뀐다(권한은 요청마다 DB에서 읽는다)
        mvc.perform(get("/api/members").header("Authorization", bearer(before))).andExpect(status().isOk());
        postLogin("editme", "newbie-pass1").andExpect(status().isUnauthorized());
        login("editme", "changed-pass1");
    }

    @Test
    void 탈퇴_처리하면_로그인도_이미_받은_토큰도_막히고_되살리면_다시_된다() throws Exception {
        long id = createdId("leaver", "COMMANDER");
        String token = login("leaver", "newbie-pass1");

        mvc.perform(delete("/api/members/" + id).header("Authorization", bearer(admin))).andExpect(status().isNoContent());
        mvc.perform(delete("/api/members/" + id).header("Authorization", bearer(admin))).andExpect(status().isNoContent());

        mvc.perform(get("/api/members/" + id).header("Authorization", bearer(admin)))
                .andExpect(jsonPath("$.status").value("INACTIVE"));
        mvc.perform(get("/api/alerts").header("Authorization", bearer(token)))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
        postLogin("leaver", "newbie-pass1").andExpect(status().isUnauthorized());

        patchMember(id, "{\"status\":\"ACTIVE\"}").andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACTIVE"));
        login("leaver", "newbie-pass1");
    }

    @Test
    void 관리자는_자기_권한과_상태를_바꾸거나_탈퇴_처리할_수_없다_409() throws Exception {
        long me = adminId();

        mvc.perform(delete("/api/members/" + me).header("Authorization", bearer(admin)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("SELF_CHANGE_NOT_ALLOWED"));
        patchMember(me, "{\"role\":\"COMMANDER\"}").andExpect(status().isConflict());
        patchMember(me, "{\"status\":\"INACTIVE\"}").andExpect(status().isConflict());
        // 자기 이름은 바꿀 수 있다
        patchMember(me, "{\"name\":\"관리자B\"}").andExpect(status().isOk()).andExpect(jsonPath("$.role").value("ADMIN"));
    }

    // ── 보조 ───────────────────────────────────────────────

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private String createJson(String username, String role) {
        return "{\"username\":\"%s\",\"password\":\"newbie-pass1\",\"name\":\"신규 지휘관\",\"role\":\"%s\"}"
                .formatted(username, role);
    }

    private ResultActions create(String username, String role) throws Exception {
        return mvc.perform(post("/api/members").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(createJson(username, role)));
    }

    private long createdId(String username, String role) throws Exception {
        String body = create(username, role).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private long adminId() throws Exception {
        String body = mvc.perform(get("/api/members").header("Authorization", bearer(admin)))
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.<java.util.List<Object>>read(body, "$[?(@.username == 'admin')].id").get(0)).longValue();
    }

    private ResultActions patchMember(long id, String json) throws Exception {
        return mvc.perform(patch("/api/members/" + id).header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private String login(String username, String password) throws Exception {
        String body = postLogin(username, password).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }

    private ResultActions postLogin(String username, String password) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)));
    }
}
