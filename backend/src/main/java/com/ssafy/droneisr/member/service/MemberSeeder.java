package com.ssafy.droneisr.member.service;

import com.ssafy.droneisr.config.AuthProperties;
import com.ssafy.droneisr.member.domain.MemberRole;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 기동할 때 설정(auth.*)의 관리자와 지휘관 계정이 없으면 만든다. 빈 DB에서도 바로 로그인할 수 있게 하려는 것이다.
 * 이미 있으면 건너뛴다. 그 뒤의 비밀번호 변경은 회원 관리 화면에서 한다(설정값을 바꿔도 기존 계정은 그대로다).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MemberSeeder implements ApplicationRunner {

    private final MemberService memberService;
    private final AuthProperties props;

    @Override
    public void run(ApplicationArguments args) {
        if (memberService.seedIfAbsent(props.adminUsername(), props.adminPassword(), props.adminName(), MemberRole.ADMIN)) {
            log.info("관리자 계정 생성: {}", props.adminUsername());
        }
        if (memberService.seedIfAbsent(props.username(), props.password(), props.name(), MemberRole.COMMANDER)) {
            log.info("지휘관 계정 생성: {}", props.username());
        }
    }
}
