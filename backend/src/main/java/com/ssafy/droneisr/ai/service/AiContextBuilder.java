package com.ssafy.droneisr.ai.service;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.ssafy.droneisr.ai.AiScope;
import com.ssafy.droneisr.alert.domain.Alert;
import com.ssafy.droneisr.alert.domain.AlertStatus;
import com.ssafy.droneisr.alert.dto.AlertSearchCondition;
import com.ssafy.droneisr.alert.repository.AlertRepository;
import com.ssafy.droneisr.common.time.Times;
import com.ssafy.droneisr.drone.domain.Drone;
import com.ssafy.droneisr.drone.domain.LinkState;
import com.ssafy.droneisr.drone.repository.DroneRepository;
import com.ssafy.droneisr.member.domain.Member;
import com.ssafy.droneisr.member.domain.MemberRole;
import com.ssafy.droneisr.member.repository.MemberRepository;
import com.ssafy.droneisr.report.client.ReportPrompt;
import com.ssafy.droneisr.report.domain.ReportStatus;
import com.ssafy.droneisr.report.domain.SituationReport;
import com.ssafy.droneisr.report.repository.SituationReportRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * AI 질의의 자료를 모은다. 질문한 사람의 권한이 볼 수 있는 범주({@link AiScope})만 DB에서 읽는다.
 * 권한 밖의 범주는 읽지도 않으므로, 질문에 어떤 지시를 넣어도 모델이 그 자료를 말할 수 없다.
 * 비밀번호 해시처럼 화면에도 나가지 않는 값은 어느 권한에도 넣지 않는다.
 */
@Component
@RequiredArgsConstructor
public class AiContextBuilder {

    static final int RECENT_ALERTS = 30;   // 최근 경보 건수. 작은 모델의 문맥 길이와 답 속도를 위해 줄인다
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss");

    private final DroneRepository droneRepository;
    private final AlertRepository alertRepository;
    private final SituationReportRepository reportRepository;
    private final MemberRepository memberRepository;

    /** 자료 글과 포함한 범주. */
    public record Context(String text, Set<AiScope> scopes) {
    }

    @Transactional(readOnly = true)
    public Context build(MemberRole role, Instant now) {
        Set<AiScope> scopes = EnumSet.noneOf(AiScope.class);
        for (AiScope scope : AiScope.values()) {
            if (scope.allows(role)) {
                scopes.add(scope);
            }
        }
        StringBuilder text = new StringBuilder("지금 시각: ").append(fmt(now)).append(" (한국 시간)\n");
        List<Alert> recent = scopes.contains(AiScope.ALERTS) || scopes.contains(AiScope.REPORTS)
                ? alertRepository.search(new AlertSearchCondition(null, null, null, null), 0, RECENT_ALERTS)
                : List.of();
        if (scopes.contains(AiScope.DRONES)) {
            appendDrones(text);
        }
        if (scopes.contains(AiScope.ALERTS)) {
            appendAlerts(text, recent);
        }
        if (scopes.contains(AiScope.REPORTS)) {
            appendReports(text, recent);
        }
        if (scopes.contains(AiScope.MEMBERS)) {
            appendMembers(text);
        }
        return new Context(text.toString(), scopes);
    }

    private void appendDrones(StringBuilder out) {
        List<Drone> drones = droneRepository.findAllByOrderByDroneIdAsc();
        out.append("\n## 드론 ").append(drones.size()).append("대\n");
        // 작은 모델이 목록을 훑어 "두절된 드론"을 찾지 못하고 "자료에 없습니다"로 답한 일이 있어(12-22) 상태별 요약을 먼저 쓴다
        out.append("연결 상태 요약: 정상 ").append(idsWith(drones, LinkState.CONNECTED))
                .append(", 두절 ").append(idsWith(drones, LinkState.LINK_LOST))
                .append(", 신호를 받은 적 없음 ").append(idsWith(drones, null)).append('\n');
        for (Drone d : drones) {
            out.append("- ").append(d.getDroneId()).append(" (").append(d.getName()).append(")")
                    .append(", 모델 ").append(orDash(d.getModel()))
                    .append(", 연결 ").append(d.getLinkState() == null ? "-" : switch (d.getLinkState()) {
                        case CONNECTED -> "정상";
                        case LINK_LOST -> "두절";
                    })
                    .append(", 마지막 신호 ").append(d.getLastSeenAt() == null ? "없음" : fmt(d.getLastSeenAt()))
                    .append(", 등록자 ").append(d.getRegisteredBy() == null ? "초기 드론" : d.getRegisteredBy().getName())
                    .append(d.getMemo() == null ? "" : ", 메모 " + d.getMemo())
                    .append('\n');
        }
    }

    private static String idsWith(List<Drone> drones, LinkState state) {
        List<String> ids = drones.stream().filter(d -> d.getLinkState() == state).map(Drone::getDroneId).toList();
        return ids.size() + "대" + (ids.isEmpty() ? "" : "(" + String.join(", ", ids) + ")");
    }

    private void appendAlerts(StringBuilder out, List<Alert> recent) {
        AlertSearchCondition all = new AlertSearchCondition(null, null, null, null);
        out.append("\n## 경보 전체 ").append(alertRepository.countMatching(all)).append("건 (처리 상태별: ");
        out.append(EnumSet.allOf(AlertStatus.class).stream()
                .map(s -> label(s) + " " + alertRepository.countMatching(new AlertSearchCondition(null, s, null, null)) + "건")
                .collect(Collectors.joining(", ")));
        out.append(")\n");
        out.append("### 최근 경보 ").append(recent.size()).append("건 (탐지 시각 최신순)\n");
        for (Alert a : recent) {
            out.append("- 경보 #").append(a.getId()).append(' ').append(fmt(a.getDetectedAt()))
                    .append(' ').append(a.getDrone().getDroneId())
                    .append(' ').append(ReportPrompt.koreanName(a.getClassName()))
                    .append(String.format(" 신뢰도 %.2f", a.getConfidence()))
                    .append(", 처리 ").append(label(a.getStatus()))
                    .append(a.isDelayed() ? ", 지연 도착" : "")
                    .append('\n');
        }
    }

    private void appendReports(StringBuilder out, List<Alert> recent) {
        List<SituationReport> reports = recent.isEmpty() ? List.of()
                : reportRepository.findByAlertIdIn(recent.stream().map(Alert::getId).toList());
        Map<Long, Alert> byId = recent.stream().collect(Collectors.toMap(Alert::getId, Function.identity()));
        // 같은 문장이 여러 경보에 붙으므로(10초 묶음) 문장마다 한 번만 쓴다
        List<String> lines = reports.stream()
                .filter(r -> r.getStatus() == ReportStatus.DONE && r.getSummary() != null)
                .sorted((x, y) -> byId.get(y.getAlert().getId()).getDetectedAt()
                        .compareTo(byId.get(x.getAlert().getId()).getDetectedAt()))
                .map(SituationReport::getSummary)
                .distinct()
                .toList();
        out.append("\n## 최근 상황 보고 문장 ").append(lines.size()).append("개 (AI 생성, 최신순)\n");
        lines.forEach(l -> out.append("- ").append(l).append('\n'));
    }

    private void appendMembers(StringBuilder out) {
        List<Member> members = memberRepository.findAllByOrderByIdAsc();
        out.append("\n## 회원 ").append(members.size()).append("명 (관리자 전용 자료)\n");
        for (Member m : members) {
            out.append("- ").append(m.getUsername()).append(" (").append(m.getName()).append(")")
                    .append(", 권한 ").append(m.getRole() == MemberRole.ADMIN ? "관리자" : "지휘관")
                    .append(", 상태 ").append(switch (m.getStatus()) {
                        case ACTIVE -> "사용";
                        case INACTIVE -> "탈퇴";
                    })
                    .append(", 가입 ").append(fmt(m.getCreatedAt()))
                    .append('\n');
        }
    }

    private static String label(AlertStatus s) {
        return switch (s) {
            case NEW -> "미처리";
            case APPROVED -> "승인";
            case DISMISSED -> "무시";
        };
    }

    private static String fmt(Instant t) {
        return t == null ? "-" : Times.kst(t).format(TIME);
    }

    private static String orDash(String s) {
        return s == null ? "-" : s;
    }
}
