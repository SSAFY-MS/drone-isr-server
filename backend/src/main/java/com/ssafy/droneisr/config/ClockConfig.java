package com.ssafy.droneisr.config;

import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 현재 시각은 항상 이 Clock으로 얻는다. 테스트에서 고정 시각으로 바꿔 끼워
 * 30초 중복 방지, 3초 두절 판정, 5초 지연 판정을 sleep 없이 검증하기 위해서다.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
