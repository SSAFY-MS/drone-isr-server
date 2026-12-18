package com.ssafy.droneisr.alert.dto;

import com.ssafy.droneisr.alert.domain.ActionType;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// 대시보드 → 지휘관 대응. operator는 받지 않는다(서버가 로그인한 지휘관으로 채운다)
public record AlertActionRequest(
        @NotNull ActionType actionType,     // APPROVE / DISMISS. 그 밖의 값은 400
        @Size(max = 500) String memo        // 선택. DB 칸 길이 500
) {
}
