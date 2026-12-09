package com.ssafy.droneisr.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/** {@code @Scheduled} 사용: 중복 방지 키 정리(1분), 통신 두절 검사(1초, B03). */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}
