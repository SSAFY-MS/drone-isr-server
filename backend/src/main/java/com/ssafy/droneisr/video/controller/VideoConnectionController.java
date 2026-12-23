package com.ssafy.droneisr.video.controller;

import java.net.URI;

import com.ssafy.droneisr.video.dto.VideoConnectionCreateRequest;
import com.ssafy.droneisr.video.dto.VideoConnectionListResponse;
import com.ssafy.droneisr.video.dto.VideoConnectionResponse;
import com.ssafy.droneisr.video.service.VideoConnectionService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// 영상 연결 관리(F13). 로그인한 사람이 부른다. 해제는 연결한 사람 또는 관리자
@RestController
@RequestMapping("/api/video-connections")
@RequiredArgsConstructor
public class VideoConnectionController {

    private final VideoConnectionService service;

    // 칸 번호 순 목록과 최대 연결 수
    @GetMapping
    public VideoConnectionListResponse list(@AuthenticationPrincipal Jwt jwt) {
        return service.list(jwt.getSubject());
    }

    // 201. 최대 수를 넘으면 409 VIDEO_CONNECTION_LIMIT, 이미 연결했으면 409 VIDEO_ALREADY_CONNECTED
    @PostMapping
    public ResponseEntity<VideoConnectionResponse> create(@Valid @RequestBody VideoConnectionCreateRequest request,
                                                          @AuthenticationPrincipal Jwt jwt) {
        VideoConnectionResponse created = service.create(request, jwt.getSubject());
        return ResponseEntity.created(URI.create("/api/video-connections/" + created.droneId())).body(created);
    }

    // 204. 연결하지 않은 드론이면 404, 남의 연결이면 403
    @DeleteMapping("/{droneId}")
    public ResponseEntity<Void> delete(@PathVariable String droneId, @AuthenticationPrincipal Jwt jwt) {
        service.delete(droneId, jwt.getSubject());
        return ResponseEntity.noContent().build();
    }
}
