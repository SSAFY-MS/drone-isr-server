package com.ssafy.droneisr.video.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// 영상 연결 등록(F13) 요청. 주소는 AI 서버의 http(s)://호스트:포트까지만 받는다. 화면이 이 주소로 영상을 요청하므로 다른 형식은 막는다
public record VideoConnectionCreateRequest(
        @NotBlank String droneId,
        @NotBlank @Size(max = 200)
        @Pattern(regexp = "^https?://[A-Za-z0-9.-]+(:[0-9]{1,5})?$", message = "http://호스트:포트 형식")
        String streamUrl
) {
}
