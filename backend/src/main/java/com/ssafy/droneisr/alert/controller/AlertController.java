package com.ssafy.droneisr.alert.controller;

import com.ssafy.droneisr.alert.dto.AlertCreateRequest;
import com.ssafy.droneisr.alert.service.AlertService;
import com.ssafy.droneisr.alert.service.ReceiveResult;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 경보를 바꾸는 요청의 입구. 조회는 {@link AlertQueryController}. */
@Slf4j
@RestController
@RequestMapping("/api/alerts")
@RequiredArgsConstructor
public class AlertController {

    private final AlertService alertService;

    /**
     * AI 서버 → 신규 표적 경보. 저장하면 201, 재전송이나 30초 중복이면 200. 본문은 없다(AI 서버가 읽지 않는다).
     * AI 서버는 이 응답을 2초까지만 기다리므로, 느린 일(보고 요청)은 여기서 하지 않는다.
     */
    @PostMapping
    public ResponseEntity<Void> receive(@Valid @RequestBody AlertCreateRequest request) {
        try {
            ReceiveResult result = alertService.receive(request);
            return ResponseEntity.status(result.isCreated() ? HttpStatus.CREATED : HttpStatus.OK).build();
        } catch (DataIntegrityViolationException e) {
            // 같은 요청 두 개가 동시에 와서 둘 다 재전송 확인을 통과한 경우, DB의 UNIQUE 제약이 하나를 막는다.
            // 트랜잭션 바깥(여기)에서 잡아야 한다. 서비스 안에서 잡으면 이미 rollback-only라 커밋 때 다시 터진다.
            log.info("동시 재전송을 UNIQUE 제약이 막음: droneId={}, trackId={}, frameId={}",
                    request.droneId(), request.trackId(), request.frameId());
            return ResponseEntity.ok().build();
        }
    }
}
