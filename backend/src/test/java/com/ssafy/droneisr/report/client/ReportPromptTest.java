package com.ssafy.droneisr.report.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * 보고 문장의 사실 정리, 프롬프트, 어순 고치기, 사실 검사(07-spec-review 27번).
 * 사례는 AI 서버 tests/test_report.py에서 옮겼다. 모델이 실제로 쓴 어긋난 문장(results/eval_report.csv)도 포함한다.
 */
class ReportPromptTest {

    private static final String PREFIX = "15시 05분 UAV-01 구역에서 ";
    private static final ReportRequest MIXED = request(names(
            "pedestrian", 10, "tricycle", 8, "awning-tricycle", 3, "car", 12, "bus", 2));

    @Test
    void 종류별_개수를_한국어로_많은_순서대로_센다() {
        ReportRequest request = request(List.of("car", "pedestrian", "car", "truck", "pedestrian", "car"));

        ReportPrompt.Facts facts = ReportPrompt.facts(request);

        assertThat(facts.time()).isEqualTo("15시 05분");
        assertThat(facts.drone()).isEqualTo("UAV-01");
        assertThat(facts.targetsText()).isEqualTo("차량 3대, 보행자 2명, 트럭 1대");
    }

    @Test
    void 개수가_같으면_목록에서_먼저_나온_종류가_앞이다() {
        assertThat(ReportPrompt.facts(request(List.of("bus", "car", "car", "bus"))).targetsText())
                .isEqualTo("버스 2대, 차량 2대");
    }

    @Test
    void 시각은_가장_이른_탐지_시각을_한국_시간으로_쓴다() {
        ReportRequest request = new ReportRequest("UAV-01", List.of(
                item("car", "2026-12-07T15:09:00+09:00"),
                item("car", "2026-12-07T06:04:30Z")));   // 15시 04분(KST)

        assertThat(ReportPrompt.facts(request).time()).isEqualTo("15시 04분");
    }

    @Test
    void 모르는_클래스는_이름을_그대로_두고_개로_센다() {
        assertThat(ReportPrompt.facts(request(List.of("drone"))).targetsText()).isEqualTo("drone 1개");
    }

    @Test
    void 예시는_각자의_사실로_만든_명세_형태의_문장이다() {
        for (ReportPrompt.Example example : ReportPrompt.EXAMPLES) {
            ReportPrompt.Facts f = example.facts();
            String targets = f.targetsText();
            assertThat(example.answer()).isEqualTo(f.prefix() + targets + ReportPrompt.subjectParticle(targets) + " 새로 포착되었다.");
        }
    }

    @Test
    void 프롬프트는_ChatML이고_문장_앞부분으로_끝난다() {
        String prompt = ReportPrompt.build(request(List.of("car")));

        assertThat(prompt).startsWith("<|im_start|>system\n" + ReportPrompt.SYSTEM_PROMPT + "<|im_end|>\n");
        assertThat(prompt).contains("새로 포착된 표적: 차량 1대");
        assertThat(prompt).endsWith("<|im_start|>assistant\n<think>\n\n</think>\n\n" + PREFIX);
    }

    @Test
    void 추론_블록과_줄바꿈을_지운다() {
        assertThat(ReportPrompt.clean("<think>생각</think>\n 차량 1대가\n 새로  포착되었다. ")).isEqualTo("차량 1대가 새로 포착되었다.");
        assertThat(ReportPrompt.clean("  \n ")).isEmpty();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            // 모델이 실제로 쓴 형태
            "10명 보행자, 12대 차량, 8대 삼륜차, 3대 차양 삼륜차, 2대 버스가 새로 포착되었다.|보행자 10명, 차량 12대, 삼륜차 8대, 차양 삼륜차 3대, 버스 2대가 새로 포착되었다.",
            // 일부만 뒤집힌 경우와 조사가 이름에 맞춰진 경우
            "보행자 10명, 차량 12대, 삼륜차 8대, 차양 삼륜차 3대, 2대 버스가 새로 포착되었다.|보행자 10명, 차량 12대, 삼륜차 8대, 차양 삼륜차 3대, 버스 2대가 새로 포착되었다.",
            // 이미 맞는 문장은 그대로
            "보행자 10명, 차량 12대, 삼륜차 8대, 차양 삼륜차 3대, 버스 2대가 새로 포착되었다.|보행자 10명, 차량 12대, 삼륜차 8대, 차양 삼륜차 3대, 버스 2대가 새로 포착되었다."
    })
    void 뒤집힌_표적을_코드가_센_표기로_고친다(String written, String expected) {
        assertThat(ReportPrompt.normalizeOrder(MIXED, PREFIX + written)).isEqualTo(PREFIX + expected);
    }

    @Test
    void 마지막_표적_뒤의_조사를_맞춘다() {
        assertThat(ReportPrompt.normalizeOrder(request(List.of("pedestrian")), PREFIX + "1명 보행자가 새로 포착되었다."))
                .isEqualTo(PREFIX + "보행자 1명이 새로 포착되었다.");
    }

    @Test
    void 더_큰_숫자_안의_개수는_건드리지_않는다() {
        String written = PREFIX + "12대 차량이 새로 포착되었다.";   // 개수가 틀린 문장. 고치지 않아야 검사에서 걸린다
        ReportRequest request = request(List.of("car", "car"));

        assertThat(ReportPrompt.normalizeOrder(request, written)).isEqualTo(written);
        assertThat(ReportPrompt.factsPreserved(request, written)).isFalse();
    }

    @Test
    void 앞부분이_다른_문장은_건드리지_않는다() {
        String written = "UAV-01 구역에서 1대 차량이 새로 포착되었다.";
        assertThat(ReportPrompt.normalizeOrder(request(List.of("car")), written)).isEqualTo(written);
    }

    @Test
    void 모르는_클래스_이름의_역슬래시와_달러는_글자로_다룬다() {
        ReportRequest request = request(List.of("x\\1$2"));
        assertThat(ReportPrompt.normalizeOrder(request, PREFIX + "1개 x\\1$2이 새로 포착되었다."))
                .isEqualTo(PREFIX + "x\\1$2 1개가 새로 포착되었다.");
    }

    @Test
    void 사실_검사는_이름과_개수가_모두_있고_다른_숫자가_없어야_통과한다() {
        ReportRequest request = request(names("motor", 10, "van", 4));
        String ok = PREFIX + "오토바이 10대, 승합차 4대가 새로 포착되었다.";

        assertThat(ReportPrompt.factsPreserved(request, ok)).isTrue();
        assertThat(ReportPrompt.factsPreserved(request, PREFIX + "10대 오토바이, 4대 승합차가 새로 포착되었다.")).isTrue();
        // 모델이 실제로 이름을 빠뜨린 문장
        assertThat(ReportPrompt.factsPreserved(request, PREFIX + "10대, 4대가 새로 포착되었다.")).isFalse();
        assertThat(ReportPrompt.factsPreserved(request, PREFIX + "오토바이 10대, 승합차 4대가 3곳에서 새로 포착되었다.")).isFalse();
        assertThat(ReportPrompt.factsPreserved(request, "16시 05분 UAV-01 구역에서 오토바이 10대, 승합차 4대가 새로 포착되었다.")).isFalse();
    }

    @Test
    void 주격_조사는_받침에_따른다() {
        assertThat(ReportPrompt.subjectParticle("차량 1대")).isEqualTo("가");
        assertThat(ReportPrompt.subjectParticle("보행자 1명")).isEqualTo("이");
        assertThat(ReportPrompt.subjectParticle("drone")).isEqualTo("이");
    }

    // ── 보조 ───────────────────────────────────────────────

    static ReportRequest request(List<String> classNames) {
        List<ReportRequest.Item> items = classNames.stream().map(name -> item(name, "2026-12-07T15:05:12+09:00")).toList();
        return new ReportRequest("UAV-01", items);
    }

    private static ReportRequest.Item item(String className, String detectedAt) {
        return new ReportRequest.Item(1, className, 0.9, OffsetDateTime.parse(detectedAt));
    }

    // ("car", 3, "bus", 2) → car 3개, bus 2개를 이 순서로 담은 목록
    static List<String> names(Object... nameAndCount) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < nameAndCount.length; i += 2) {
            names.addAll(Collections.nCopies((Integer) nameAndCount[i + 1], (String) nameAndCount[i]));
        }
        return names;
    }
}
