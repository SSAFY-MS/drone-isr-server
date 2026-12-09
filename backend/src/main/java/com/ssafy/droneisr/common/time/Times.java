package com.ssafy.droneisr.common.time;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * 시간 변환을 한 곳에서 한다. DB와 엔티티는 {@link Instant}(UTC 기준 한 시점),
 * API 응답은 명세대로 {@code +09:00} 오프셋이 붙은 {@link OffsetDateTime}이다.
 * Instant를 그대로 응답에 쓰면 "Z"(UTC)로 나가 명세와 어긋난다.
 */
public final class Times {

    public static final ZoneOffset KST = ZoneOffset.ofHours(9);

    private Times() {
    }

    public static OffsetDateTime kst(Instant instant) {
        return instant == null ? null : instant.atOffset(KST);
    }
}
