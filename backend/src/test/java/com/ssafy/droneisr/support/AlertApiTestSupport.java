package com.ssafy.droneisr.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.transaction.annotation.Transactional;

/**
 * 경보 API 통합 테스트의 공통 준비. H2(test 프로필) + MockMvc + 움직이는 시계.
 * 각 테스트는 트랜잭션 안에서 돌고 끝나면 롤백된다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TestClockConfig.class, TestAuthConfig.class})
@Transactional
public abstract class AlertApiTestSupport {

    protected static final ZoneOffset KST = ZoneOffset.ofHours(9);

    @Autowired protected MockMvc mvc;
    @Autowired protected MutableClock clock;

    protected Instant now;

    @BeforeEach
    void advanceClock() {
        // 스로틀러는 메모리라 테스트끼리 공유된다. 시계를 1시간씩 넘겨 앞 테스트의 기록이 만료되게 한다.
        clock.advance(Duration.ofHours(1));
        now = clock.instant();
    }

    /** AI 서버(sender.py)와 같은 형식으로 경보를 보낸다. */
    protected ResultActions postAlert(int trackId, int frameId, Instant detectedAt) throws Exception {
        return postRaw(body("UAV-01", trackId, frameId, detectedAt));
    }

    protected ResultActions postRaw(String json) throws Exception {
        return mvc.perform(post("/api/alerts").contentType(MediaType.APPLICATION_JSON).content(json));
    }

    protected static String body(String droneId, int trackId, int frameId, Instant detectedAt) {
        return """
                {"droneId":"%s","trackId":%d,"className":"car","confidence":0.91,
                 "bbox":[412,220,64,38],"frameId":%d,"detectedAt":"%s"}
                """.formatted(droneId, trackId, frameId, kst(detectedAt));
    }

    protected static String kst(Instant instant) {
        return OffsetDateTime.ofInstant(instant, KST).toString();
    }

    /**
     * 응답 시간이 +09:00이고 기대한 시점과 같은지 본다. 문자열로 비교하지 않는다:
     * 소수 초의 끝자리 0이 빠지므로(.100 → .1) 글자는 달라도 같은 시각일 수 있다(07-spec-review 23번).
     */
    protected static void assertKst(String actual, Instant expected) {
        OffsetDateTime time = OffsetDateTime.parse(actual);
        org.assertj.core.api.Assertions.assertThat(time.getOffset()).isEqualTo(KST);
        org.assertj.core.api.Assertions.assertThat(time.toInstant()).isEqualTo(expected);
    }

    protected static ResultMatcher badRequest() {
        return ResultMatcher.matchAll(status().isBadRequest(), jsonPath("$.code").value("VALIDATION_FAILED"));
    }
}
