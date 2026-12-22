package com.ssafy.droneisr.report.client;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.ssafy.droneisr.common.time.Times;

/**
 * 상황 보고 문장의 사실 정리, 프롬프트 조립, 결과 검사(07-spec-review 27번).
 * AI 서버 app/report.py에 있던 로직을 그대로 옮겼다. 측정 근거(results/eval_report.csv)도 그쪽 것이다.
 *
 * <p>세는 일과 사실 검사는 코드가 하고, 모델은 "(시각) (구역)에서 (표적)이 새로 포착되었다." 문장의
 * 뒷부분을 잇기만 한다. 작은 모델(qwen3:4b)은 목록을 세다 틀리기 쉽기 때문이다.
 */
public final class ReportPrompt {

    // 클래스 이름 → {보고에 쓸 한국어 이름, 세는 단위}. VisDrone 10종과 COCO의 사람·차량류
    private static final Map<String, String[]> CLASS_KO = Map.ofEntries(
            Map.entry("pedestrian", new String[]{"보행자", "명"}),
            Map.entry("people", new String[]{"사람", "명"}),
            Map.entry("person", new String[]{"사람", "명"}),
            Map.entry("bicycle", new String[]{"자전거", "대"}),
            Map.entry("car", new String[]{"차량", "대"}),
            Map.entry("van", new String[]{"승합차", "대"}),
            Map.entry("truck", new String[]{"트럭", "대"}),
            Map.entry("tricycle", new String[]{"삼륜차", "대"}),
            Map.entry("awning-tricycle", new String[]{"차양 삼륜차", "대"}),
            Map.entry("bus", new String[]{"버스", "대"}),
            Map.entry("motor", new String[]{"오토바이", "대"}),
            Map.entry("motorcycle", new String[]{"오토바이", "대"}));

    static final String SYSTEM_PROMPT = "너는 드론 영상 관제 화면의 보고 문장을 쓰는 보조다. "
            + "주어진 사실만으로 한국어 한 문장을 쓴다. "
            + "사실에 없는 내용(의도, 위험 판단, 추측, 권고)은 쓰지 않는다. "
            + "숫자와 이름은 주어진 그대로 쓴다. 문장 하나만 출력하고 다른 말은 덧붙이지 않는다.";

    // 답의 형태를 보여 주는 예시(few-shot). 지시문만 주면 "차량 2대"를 "2대 차량"으로 뒤집어 쓴 문장이 30건 중 17건이었다.
    // 한 자리 수, 두 자리 수, 여러 종류를 하나씩 보여 준다. 실제 입력과 섞이지 않게 드론과 시각은 입력에 없는 값으로 둔다
    static final List<Example> EXAMPLES = List.of(
            new Example(new Facts("09시 30분", "UAV-02", List.of(new Target("트럭", "3대"), new Target("사람", "2명"))),
                    "09시 30분 UAV-02 구역에서 트럭 3대, 사람 2명이 새로 포착되었다."),
            new Example(new Facts("11시 47분", "UAV-03", List.of(new Target("보행자", "14명"))),
                    "11시 47분 UAV-03 구역에서 보행자 14명이 새로 포착되었다."),
            new Example(new Facts("18시 02분", "UAV-02",
                    List.of(new Target("오토바이", "21대"), new Target("차량", "10대"), new Target("자전거", "1대"))),
                    "18시 02분 UAV-02 구역에서 오토바이 21대, 차량 10대, 자전거 1대가 새로 포착되었다."));

    // ChatML(Qwen 계열의 대화 형식). 빈 추론 블록을 미리 넣어 답을 바로 쓰게 한다
    private static final String ANSWER_START = "<|im_start|>assistant\n<think>\n\n</think>\n\n";
    private static final Pattern THINK_BLOCK = Pattern.compile("<think>.*?</think>", Pattern.DOTALL);
    private static final Pattern NUMBER = Pattern.compile("\\d+");

    private ReportPrompt() {
    }

    /** 클래스 이름의 한국어 이름(예: car → 차량). 모르는 이름은 그대로. AI 질의 자료에도 쓴다. */
    public static String koreanName(String className) {
        String[] ko = CLASS_KO.get(className);
        return ko == null ? className : ko[0];
    }

    /** 표적 하나. name은 "차량", quantity는 "2대"처럼 개수와 단위다. */
    public record Target(String name, String quantity) {
        String text() {
            return name + " " + quantity;
        }

        String reversed() {
            return quantity + " " + name;
        }
    }

    /** 코드가 먼저 정리한 사실. 시각은 가장 이른 탐지 시각(한국 시간)이다. */
    public record Facts(String time, String drone, List<Target> targets) {
        public String targetsText() {
            return String.join(", ", targets.stream().map(Target::text).toList());
        }

        String prefix() {
            return time + " " + drone + " 구역에서 ";
        }
    }

    record Example(Facts facts, String answer) {
    }

    /**
     * 시각과 종류별 개수를 정리한다. 개수가 같은 종류는 요청 목록에서 먼저 나온 순서를 따른다
     * (요청은 탐지 시각 최신순이다. AI 서버의 Counter.most_common과 같은 순서).
     */
    public static Facts facts(ReportRequest request) {
        OffsetDateTime first = request.alerts().stream()
                .map(item -> item.detectedAt().withOffsetSameInstant(Times.KST))
                .min(Comparator.naturalOrder())
                .orElseThrow(() -> new IllegalArgumentException("경보가 1건 이상 있어야 한다"));
        Map<String, Integer> counts = new LinkedHashMap<>();
        request.alerts().forEach(item -> counts.merge(item.className(), 1, Integer::sum));
        List<Map.Entry<String, Integer>> ordered = new ArrayList<>(counts.entrySet());
        ordered.sort(Map.Entry.<String, Integer>comparingByValue().reversed());   // 안정 정렬이라 같은 개수는 순서 유지
        List<Target> targets = ordered.stream().map(entry -> {
            String[] ko = CLASS_KO.getOrDefault(entry.getKey(), new String[]{entry.getKey(), "개"});
            return new Target(ko[0], entry.getValue() + ko[1]);
        }).toList();
        return new Facts(String.format("%02d시 %02d분", first.getHour(), first.getMinute()), request.droneId(), targets);
    }

    /** 보고 문장의 앞부분(시각과 구역). 코드가 미리 써 두고 모델은 그 뒤만 잇는다. */
    public static String sentencePrefix(ReportRequest request) {
        return facts(request).prefix();
    }

    /**
     * 모델에 그대로 넣을 프롬프트. Ollama /api/generate에 raw로 보낸다.
     * 대화 API(/api/chat)에 맡기지 않는 이유: qwen3:4b는 think:false로도 영어 추론문을 본문에 섞어 낸다.
     * 답의 앞부분을 미리 채워 두면 모델이 추론 없이 문장을 이어 쓴다.
     */
    public static String build(ReportRequest request) {
        StringBuilder prompt = new StringBuilder(turn("system", SYSTEM_PROMPT));
        for (Example example : EXAMPLES) {
            prompt.append(turn("user", factsMessage(example.facts())));
            prompt.append(turn("assistant", example.answer()));
        }
        Facts facts = facts(request);
        prompt.append(turn("user", factsMessage(facts)));
        return prompt.append(ANSWER_START).append(facts.prefix()).toString();
    }

    static String factsMessage(Facts facts) {
        return "시각: " + facts.time() + "\n"
                + "구역: " + facts.drone() + " 구역\n"
                + "새로 포착된 표적: " + facts.targetsText() + "\n\n"
                + "위 사실을 '(시각) (구역)에서 (표적)이 새로 포착되었다.' 형태의 한 문장으로 써라. "
                + "표적의 이름과 개수는 주어진 표기와 순서 그대로 쓴다.";
    }

    private static String turn(String role, String content) {
        return "<|im_start|>" + role + "\n" + content + "<|im_end|>\n";
    }

    /** 추론 내용이 본문에 섞여 나온 경우를 지우고 한 줄로 만든다. */
    public static String clean(String text) {
        String stripped = THINK_BLOCK.matcher(text).replaceAll("").trim();
        return stripped.isEmpty() ? "" : String.join(" ", stripped.split("\\s+"));
    }

    /** 주격 조사. 마지막 글자에 받침이 있으면 '이', 없으면 '가'(한글 음절이 아니면 '이'). */
    static String subjectParticle(String word) {
        char last = word.charAt(word.length() - 1);
        if (last < '가' || last > '힣') {
            return "이";
        }
        return (last - '가') % 28 != 0 ? "이" : "가";
    }

    /**
     * 개수를 이름 앞에 쓴 표적("2대 차량")을 코드가 센 표기("차량 2대")로 바꾸고, 표적 목록 뒤의 조사를 맞춘다.
     * 예시 3쌍을 줘도 30가지 입력 중 10~13건에서 개수를 앞에 썼다. 사실은 같고 어순만 달라 다시 쓰게 하지 않고 고친다.
     * 앞부분(시각과 구역)이 다르면 손대지 않는다.
     */
    public static String normalizeOrder(ReportRequest request, String summary) {
        Facts facts = facts(request);
        String prefix = facts.prefix();
        if (!summary.startsWith(prefix)) {
            return summary;
        }
        String rest = summary.substring(prefix.length());
        // 긴 이름부터 바꾼다("차양 삼륜차"를 먼저 바꿔야 "삼륜차"가 그 안을 건드리지 않는다)
        List<Target> longestFirst = new ArrayList<>(facts.targets());
        longestFirst.sort(Comparator.comparingInt((Target t) -> t.name().length()).reversed());
        for (Target target : longestFirst) {
            // 앞에 숫자가 붙은 경우("12대 차량" 안의 "2대 차량")는 다른 개수라 건드리지 않는다
            rest = standalone(target.reversed()).matcher(rest).replaceAll(Matcher.quoteReplacement(target.text()));
        }
        String targets = facts.targetsText();
        if (rest.startsWith(targets) && rest.length() > targets.length()) {
            char particle = rest.charAt(targets.length());
            if (particle == '이' || particle == '가') {
                rest = targets + subjectParticle(targets) + rest.substring(targets.length() + 1);
            }
        }
        return prefix + rest;
    }

    private static Pattern standalone(String text) {
        return Pattern.compile("(?<!\\d)" + Pattern.quote(text));
    }

    /**
     * 보고 문장이 코드가 정리한 사실을 담는지 본다. 시각과 구역이 그대로이고, 표적마다 이름과 개수가
     * 어느 어순으로든 있으며, 그 밖의 숫자가 없어야 한다. 이름이나 개수가 빠지거나 바뀐 문장은 지휘관에게 보내지 않는다.
     */
    public static boolean factsPreserved(ReportRequest request, String summary) {
        Facts facts = facts(request);
        if (!summary.startsWith(facts.prefix())) {
            return false;
        }
        String rest = summary.substring(facts.prefix().length());
        // 앞에 숫자가 붙은 것("12대 차량" 안의 "2대 차량")은 다른 개수라 일치로 보지 않는다(AI 서버 검사에 없던 부분)
        boolean allPresent = facts.targets().stream()
                .allMatch(t -> rest.contains(t.text()) || standalone(t.reversed()).matcher(rest).find());
        if (!allPresent) {
            return false;
        }
        Matcher numbers = NUMBER.matcher(rest);
        int count = 0;
        while (numbers.find()) {
            count++;
        }
        return count == facts.targets().size();
    }
}
