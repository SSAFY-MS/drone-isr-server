package com.ssafy.droneisr.drone.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;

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
 * 드론 관리 API(도메인 데이터 F1301~F1304). 로그인한 사람은 누구나 등록하고 보며,
 * 수정·삭제는 등록한 사람 또는 관리자만 한다. 기동 때 넣은 초기 드론(UAV-01)은 등록자가 없어 관리자만 바꾼다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DroneApiTest {

    @Autowired MockMvc mvc;

    private String admin;
    private String commander;

    @BeforeEach
    void setUp() throws Exception {
        admin = login("admin", "admin1234");
        commander = login("commander", "commander1234");
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mvc.perform(get("/api/drones")).andExpect(status().isUnauthorized());
    }

    @Test
    void 지휘관이_등록하면_201이고_등록자가_남는다() throws Exception {
        create(commander, "UAV-77", "정찰 77호", "X-8", "시험 기체")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/drones/UAV-77"))
                .andExpect(jsonPath("$.droneId").value("UAV-77"))
                .andExpect(jsonPath("$.model").value("X-8"))
                .andExpect(jsonPath("$.linkState").value("CONNECTED"))
                .andExpect(jsonPath("$.registeredBy.username").value("commander"))
                .andExpect(jsonPath("$.editable").value(true));

        mvc.perform(get("/api/drones/UAV-77").header("Authorization", bearer(commander)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("정찰 77호"))
                .andExpect(jsonPath("$.memo").value("시험 기체"));
        // 목록은 드론 ID 순이고 초기 드론은 등록자가 없다
        mvc.perform(get("/api/drones").header("Authorization", bearer(commander)))
                .andExpect(jsonPath("$[0].droneId").value("UAV-01"))
                .andExpect(jsonPath("$[0].registeredBy").doesNotExist())
                .andExpect(jsonPath("$[0].editable").value(false))
                .andExpect(jsonPath("$[1].droneId").value("UAV-77"));
        // 대시보드 상태 줄에도 바로 나온다
        mvc.perform(get("/api/drones/status").header("Authorization", bearer(commander)))
                .andExpect(jsonPath("$[1].droneId").value("UAV-77"));
    }

    @Test
    void 같은_ID는_409이고_형식이_틀리면_400() throws Exception {
        create(commander, "UAV-01", "중복", null, null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DRONE_ID_TAKEN"));
        create(commander, "uav 1", "소문자와 공백", null, null)
                .andExpect(status().isBadRequest());
        create(commander, "UAV-78", " ", null, null)
                .andExpect(status().isBadRequest());
    }

    @Test
    void 남이_등록한_드론은_지휘관이_고칠_수_없고_관리자는_고친다() throws Exception {
        create(admin, "UAV-79", "관리자 기체", null, null).andExpect(status().isCreated());

        mvc.perform(get("/api/drones/UAV-79").header("Authorization", bearer(commander)))
                .andExpect(jsonPath("$.editable").value(false));
        update(commander, "UAV-79", "바꿔 봄", null, null)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(delete("/api/drones/UAV-79").header("Authorization", bearer(commander)))
                .andExpect(status().isForbidden());
        // 초기 드론도 지휘관은 못 고친다
        update(commander, "UAV-01", "바꿔 봄", null, null).andExpect(status().isForbidden());

        update(admin, "UAV-01", "주 정찰기", "M-1", "기동 때 넣은 드론")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("주 정찰기"))
                .andExpect(jsonPath("$.model").value("M-1"))
                .andExpect(jsonPath("$.updatedAt").isNotEmpty());
    }

    @Test
    void 등록한_사람은_고치고_빈_모델과_메모는_지운다() throws Exception {
        create(commander, "UAV-80", "처음 이름", "X-8", "메모").andExpect(status().isCreated());

        update(commander, "UAV-80", "바꾼 이름", "", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("바꾼 이름"))
                .andExpect(jsonPath("$.model").doesNotExist())
                .andExpect(jsonPath("$.memo").doesNotExist())
                .andExpect(jsonPath("$.registeredBy.username").value("commander"));
        update(commander, "UAV-404", "없음", null, null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DRONE_NOT_FOUND"));
    }

    @Test
    void 경보가_없으면_연결_이력과_함께_지우고_경보가_있으면_409() throws Exception {
        create(commander, "UAV-81", "지울 기체", null, null).andExpect(status().isCreated());
        create(commander, "UAV-82", "경보 난 기체", null, null).andExpect(status().isCreated());
        // 새 드론도 바로 신호를 받는다(감시 시작). 신호는 연결 이력이 아니라 마지막 수신 시각만 바꾼다
        mvc.perform(post("/api/heartbeat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"droneId\":\"UAV-81\",\"streamOk\":true,\"fps\":12.0}"))
                .andExpect(status().is2xxSuccessful());
        mvc.perform(post("/api/alerts").contentType(MediaType.APPLICATION_JSON).content("""
                        {"droneId":"UAV-82","trackId":1,"className":"car","confidence":0.91,
                         "bbox":[412,220,64,38],"frameId":1,"detectedAt":"%s"}
                        """.formatted(OffsetDateTime.now())))
                .andExpect(status().isCreated());

        mvc.perform(delete("/api/drones/UAV-82").header("Authorization", bearer(commander)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DRONE_HAS_ALERTS"));
        mvc.perform(delete("/api/drones/UAV-81").header("Authorization", bearer(commander)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/drones/UAV-81").header("Authorization", bearer(commander)))
                .andExpect(status().isNotFound());
    }

    private ResultActions create(String token, String droneId, String name, String model, String memo) throws Exception {
        return mvc.perform(post("/api/drones").header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(json(droneId, name, model, memo)));
    }

    private ResultActions update(String token, String droneId, String name, String model, String memo) throws Exception {
        return mvc.perform(put("/api/drones/" + droneId).header("Authorization", bearer(token))
                .contentType(MediaType.APPLICATION_JSON).content(json(null, name, model, memo)));
    }

    private static String json(String droneId, String name, String model, String memo) {
        return "{%s\"name\":%s,\"model\":%s,\"memo\":%s}".formatted(
                droneId == null ? "" : "\"droneId\":\"" + droneId + "\",", q(name), q(model), q(memo));
    }

    private static String q(String s) {
        return s == null ? "null" : "\"" + s + "\"";
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }
}
