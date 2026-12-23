package com.ssafy.droneisr.config;

import java.time.Duration;
import java.util.List;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * application.yml의 {@code isr.*} 설정값. 이름과 기본값은 docs specs/04-api.md 7절을 따른다.
 */
@Validated
@ConfigurationProperties(prefix = "isr")
public record IsrProperties(
        @NotNull Duration linkLostThreshold,
        @NotNull Duration throttleWindow,
        @NotNull Duration delayedThreshold,
        @NotNull Duration reportTimeout,
        @NotNull Duration reportInterval,
        @Positive int reportMaxAlerts,
        @NotBlank String ollamaBaseUrl,
        @NotBlank String reportModel,
        @Positive int maxVideoConnections,
        List<String> seedDrones
) {
    public IsrProperties {
        seedDrones = seedDrones == null ? List.of() : List.copyOf(seedDrones);
    }
}
