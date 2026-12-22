package com.ssafy.droneisr.drone.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// 드론 수정(F1303) 요청. 수정 화면이 기존 값을 채워 보내므로 세 값을 모두 받아 바꾼다(빈 모델·메모는 지운다)
// 드론 ID, 등록자, 연결 상태는 바꿀 수 없다
public record DroneUpdateRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 50) String model,
        @Size(max = 200) String memo
) {
}
