package com.ssafy.droneisr.ai;

import java.util.Set;

import com.ssafy.droneisr.member.domain.MemberRole;

/**
 * AI 질의가 참고할 수 있는 자료의 범주와, 범주마다 볼 수 있는 권한(F1310, 07-spec-review 31번).
 * 화면과 API에서 그 권한이 볼 수 있는 것과 같게 둔다. 회원 목록은 회원 관리(/api/members)와 같이 관리자만이다.
 * 권한 밖의 범주는 자료를 아예 모으지 않으므로 모델에 들어가지 않는다(프롬프트로 막지 않는다).
 */
public enum AiScope {
    DRONES("드론", Set.of(MemberRole.COMMANDER, MemberRole.ADMIN)),
    ALERTS("경보", Set.of(MemberRole.COMMANDER, MemberRole.ADMIN)),
    REPORTS("상황 보고", Set.of(MemberRole.COMMANDER, MemberRole.ADMIN)),
    MEMBERS("회원", Set.of(MemberRole.ADMIN));

    private final String label;
    private final Set<MemberRole> roles;

    AiScope(String label, Set<MemberRole> roles) {
        this.label = label;
        this.roles = roles;
    }

    public String label() {
        return label;
    }

    public boolean allows(MemberRole role) {
        return roles.contains(role);
    }
}
