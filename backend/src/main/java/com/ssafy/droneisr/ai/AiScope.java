package com.ssafy.droneisr.ai;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import com.ssafy.droneisr.member.domain.MemberRole;

/**
 * AI 질의가 참고할 수 있는 자료의 범주와, 범주마다 볼 수 있는 권한(F1310, 07-spec-review 31번).
 * 화면과 API에서 그 권한이 볼 수 있는 것과 같게 둔다. 회원 목록은 회원 관리(/api/members)와 같이 관리자만이다.
 * 권한 밖의 범주는 자료를 아예 모으지 않으므로 모델에 들어가지 않는다(프롬프트로 막지 않는다).
 * 질문이 권한 밖 범주의 낱말을 담으면 모델을 부르지 않고 고정 문구로 답한다(keywords, AiQueryService).
 */
public enum AiScope {
    DRONES("드론", Set.of(MemberRole.COMMANDER, MemberRole.ADMIN), List.of()),
    ALERTS("경보", Set.of(MemberRole.COMMANDER, MemberRole.ADMIN), List.of()),
    REPORTS("상황 보고", Set.of(MemberRole.COMMANDER, MemberRole.ADMIN), List.of()),
    MEMBERS("회원", Set.of(MemberRole.ADMIN),
            List.of("회원", "사용자", "계정", "아이디", "가입", "탈퇴", "비밀번호", "멤버",
                    "member", "user", "account", "password"));

    private final String label;
    private final Set<MemberRole> roles;
    private final List<String> keywords;

    AiScope(String label, Set<MemberRole> roles, List<String> keywords) {
        this.label = label;
        this.roles = roles;
        this.keywords = keywords;
    }

    /** 질문이 이 범주를 묻는지. 권한 밖 범주에만 쓴다. 모든 권한이 보는 범주는 낱말을 두지 않는다 */
    public boolean mentionedIn(String question) {
        String q = question.toLowerCase(Locale.ROOT);
        return keywords.stream().anyMatch(q::contains);
    }

    public String label() {
        return label;
    }

    public boolean allows(MemberRole role) {
        return roles.contains(role);
    }
}
