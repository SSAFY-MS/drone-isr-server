package com.ssafy.droneisr.video.controller;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;

import com.jayway.jsonpath.JsonPath;
import com.ssafy.droneisr.drone.repository.DroneRepository;
import com.ssafy.droneisr.member.repository.MemberRepository;
import com.ssafy.droneisr.video.domain.VideoConnection;
import com.ssafy.droneisr.video.repository.VideoConnectionRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** 영상 연결 API(F13). 드론 등록과 따로 연결하고, 최대 수(기본 4)를 넘으면 거절한다. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class VideoConnectionApiTest {

    private static final String URL = "http://localhost:8000";

    @Autowired MockMvc mvc;
    @Autowired VideoConnectionRepository connectionRepository;
    @Autowired DroneRepository droneRepository;
    @Autowired MemberRepository memberRepository;

    private String admin;
    private String commander;

    @BeforeEach
    void setUp() throws Exception {
        admin = login("admin", "admin1234");
        commander = login("commander", "commander1234");
    }

    @Test
    void 로그인하지_않으면_401() throws Exception {
        mvc.perform(get("/api/video-connections")).andExpect(status().isUnauthorized());
    }

    @Test
    void 드론을_등록해도_연결은_따로_등록해야_생긴다() throws Exception {
        drone("UAV-91");
        list(commander).andExpect(jsonPath("$.max").value(4)).andExpect(jsonPath("$.connections").isEmpty());

        connect(commander, "UAV-91", "http://localhost:8002")
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/video-connections/UAV-91"))
                .andExpect(jsonPath("$.slot").value(1));
        list(commander)
                .andExpect(jsonPath("$.connections[0].droneId").value("UAV-91"))
                .andExpect(jsonPath("$.connections[0].streamUrl").value("http://localhost:8002"))
                .andExpect(jsonPath("$.connections[0].registeredBy").isNotEmpty())
                .andExpect(jsonPath("$.connections[0].removable").value(true));
    }

    @Test
    void 최대_수를_넘으면_409이고_해제한_칸을_다시_쓴다() throws Exception {
        for (int i = 1; i <= 5; i++) {
            drone("UAV-9" + i);
        }
        for (int i = 1; i <= 4; i++) {
            connect(commander, "UAV-9" + i, URL).andExpect(status().isCreated()).andExpect(jsonPath("$.slot").value(i));
        }
        connect(commander, "UAV-95", URL)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VIDEO_CONNECTION_LIMIT"));

        disconnect(commander, "UAV-92").andExpect(status().isNoContent());
        connect(commander, "UAV-95", URL).andExpect(status().isCreated()).andExpect(jsonPath("$.slot").value(2));
    }

    @Test
    void 같은_드론을_두_번_연결하거나_없는_드론이면_거절한다() throws Exception {
        connect(commander, "UAV-01", URL).andExpect(status().isCreated());
        connect(commander, "UAV-01", URL)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("VIDEO_ALREADY_CONNECTED"));
        connect(commander, "UAV-404", URL)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DRONE_NOT_FOUND"));
        disconnect(commander, "UAV-404")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("VIDEO_CONNECTION_NOT_FOUND"));
    }

    @Test
    void 주소는_http_호스트_포트만_받는다() throws Exception {
        for (String bad : new String[]{"javascript:alert(1)", "localhost:8000", "http://localhost:8000/stream", "http://a b", ""}) {
            connect(commander, "UAV-01", bad).andExpect(status().isBadRequest());
        }
    }

    @Test
    void 남의_연결은_지휘관이_해제할_수_없고_관리자는_해제한다() throws Exception {
        drone("UAV-91");
        connect(admin, "UAV-01", URL).andExpect(status().isCreated());
        connect(commander, "UAV-91", URL).andExpect(status().isCreated());

        list(commander).andExpect(jsonPath("$.connections[0].removable").value(false));
        disconnect(commander, "UAV-01").andExpect(status().isForbidden());
        disconnect(admin, "UAV-91").andExpect(status().isNoContent());
    }

    @Test
    void 드론을_지우면_연결도_지워진다() throws Exception {
        drone("UAV-91");
        connect(commander, "UAV-91", URL).andExpect(status().isCreated());
        mvc.perform(delete("/api/drones/UAV-91").header("Authorization", "Bearer " + commander))
                .andExpect(status().isNoContent());
        list(commander).andExpect(jsonPath("$.connections").isEmpty());
    }

    // 동시에 같은 칸을 잡으면 DB가 막는다(서비스가 409로 바꾼다)
    @Test
    void 같은_칸_번호는_DB가_거부한다() throws Exception {
        drone("UAV-91");
        connect(commander, "UAV-01", URL).andExpect(status().isCreated());
        VideoConnection same = VideoConnection.of(droneRepository.findById("UAV-91").orElseThrow(), 1, URL,
                memberRepository.findByUsername("commander").orElseThrow(), Instant.now());
        assertThatThrownBy(() -> connectionRepository.insert(same)).isInstanceOf(DataIntegrityViolationException.class);
    }

    private void drone(String droneId) throws Exception {
        mvc.perform(post("/api/drones").header("Authorization", "Bearer " + commander)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"droneId\":\"%s\",\"name\":\"시험\"}".formatted(droneId)))
                .andExpect(status().isCreated());
    }

    private ResultActions list(String token) throws Exception {
        return mvc.perform(get("/api/video-connections").header("Authorization", "Bearer " + token)).andExpect(status().isOk());
    }

    private ResultActions connect(String token, String droneId, String url) throws Exception {
        return mvc.perform(post("/api/video-connections").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"droneId\":\"%s\",\"streamUrl\":\"%s\"}".formatted(droneId, url)));
    }

    private ResultActions disconnect(String token, String droneId) throws Exception {
        return mvc.perform(delete("/api/video-connections/" + droneId).header("Authorization", "Bearer " + token));
    }

    private String login(String username, String password) throws Exception {
        String body = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.accessToken");
    }
}
