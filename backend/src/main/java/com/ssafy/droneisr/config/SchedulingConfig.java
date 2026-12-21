package com.ssafy.droneisr.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * {@code @Scheduled} 사용: 중복 방지 키 정리(1분), 통신 두절 검사(1초, B03), 상황 보고 타이머(10초 fixedDelay, B06).
 * 테스트에서는 {@code isr.scheduling-enabled: false}로 끈다. 켜 두면 테스트 도중 1초 검사가 실제 시계와 무관하게
 * 돌아 LINK_LOST를 기록하므로 결과가 흔들린다. 테스트는 check()를 직접 부른다. 설정이 없으면 켜진다.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "isr", name = "scheduling-enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
