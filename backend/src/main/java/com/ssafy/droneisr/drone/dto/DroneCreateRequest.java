package com.ssafy.droneisr.drone.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 드론 등록(F1301) 요청. 드론 ID와 이름은 필수, 모델과 메모는 선택이다
public record DroneCreateRequest(
        @NotBlank @Pattern(regexp = "^[A-Z0-9][A-Z0-9-]{1,31}$", message = "영문 대문자, 숫자, -로 2~32자") String droneId,
        @NotBlank @Size(max = 100) String name,
        @Size(max = 50) String model,
        @Size(max = 200) String memo
) {
}
