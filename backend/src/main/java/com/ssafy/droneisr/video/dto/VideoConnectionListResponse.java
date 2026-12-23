package com.ssafy.droneisr.video.dto;

import java.util.List;

// 연결 목록(F13)과 최대 연결 수(isr.max-video-connections). 화면이 "3 / 4"와 등록 버튼 막기에 쓴다
public record VideoConnectionListResponse(int max, List<VideoConnectionResponse> connections) {
}
