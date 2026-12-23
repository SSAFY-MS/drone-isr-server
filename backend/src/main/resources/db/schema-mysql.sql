-- MySQL 8 스키마(isr.persistence=mybatis이고 DB_URL이 jdbc:mysql:일 때 기동하면 실행된다). 이미 있으면 건너뛴다.
-- PostgreSQL 판(schema-postgresql.sql)과 테이블, 컬럼, 제약 이름이 같다. 다른 점:
--   시각은 DATETIME(6)에 UTC로 넣는다(DB_URL에 connectionTimeZone=UTC. JPA 모드의 Hibernate도 UTC로 넣는다), id는 AUTO_INCREMENT,
--   delayed는 MySQL 예약어라 백틱으로 감싼다(매퍼도 MySQL에서만 감싼다), 인덱스는 CREATE TABLE 안에 둔다
--   (MySQL에는 CREATE INDEX IF NOT EXISTS가 없다)

-- 대시보드 사용자(F1305~F1309). 비밀번호는 BCrypt 해시, 탈퇴는 status = INACTIVE
CREATE TABLE IF NOT EXISTS member (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(32)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    name          VARCHAR(50)  NOT NULL,
    role          VARCHAR(16)  NOT NULL,
    status        VARCHAR(16)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    updated_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uq_member_username UNIQUE (username)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- drone의 model ~ updated_at은 12-22(드론 관리)에 더했다. 그 전에 만든 DB에는 SchemaUpgrader가 기동할 때 더한다
CREATE TABLE IF NOT EXISTS drone (
    drone_id         VARCHAR(32)  NOT NULL PRIMARY KEY,
    name             VARCHAR(100) NOT NULL,
    link_state       VARCHAR(16)  NOT NULL,
    last_seen_at     DATETIME(6)  NULL,
    model            VARCHAR(50)  NULL,
    memo             VARCHAR(200) NULL,
    registered_by_id BIGINT       NULL,
    created_at       DATETIME(6)  NULL,
    updated_at       DATETIME(6)  NULL,
    CONSTRAINT fk_drone_registered_by FOREIGN KEY (registered_by_id) REFERENCES member (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS alert (
    id          BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    drone_id    VARCHAR(32) NOT NULL,
    track_id    INT         NOT NULL,
    frame_id    INT         NOT NULL,
    class_name  VARCHAR(32) NOT NULL,
    confidence  DOUBLE      NOT NULL,
    bbox        VARCHAR(64) NOT NULL,
    status      VARCHAR(16) NOT NULL,
    `delayed`   BOOLEAN     NOT NULL,
    detected_at DATETIME(6) NOT NULL,
    received_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_alert_idempotency UNIQUE (drone_id, track_id, frame_id),
    INDEX idx_alert_drone_detected (drone_id, detected_at),
    CONSTRAINT fk_alert_drone FOREIGN KEY (drone_id) REFERENCES drone (drone_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS alert_action (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    alert_id    BIGINT       NOT NULL,
    action_type VARCHAR(16)  NOT NULL,
    operator    VARCHAR(50)  NOT NULL,
    memo        VARCHAR(500) NULL,
    acted_at    DATETIME(6)  NOT NULL,
    CONSTRAINT fk_alert_action_alert FOREIGN KEY (alert_id) REFERENCES alert (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS link_event (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    drone_id   VARCHAR(32) NOT NULL,
    state      VARCHAR(16) NOT NULL,
    changed_at DATETIME(6) NOT NULL,
    INDEX idx_link_event_drone_changed (drone_id, changed_at),
    CONSTRAINT fk_link_event_drone FOREIGN KEY (drone_id) REFERENCES drone (drone_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE IF NOT EXISTS situation_report (
    id         BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    alert_id   BIGINT      NOT NULL,
    summary    TEXT        NULL,
    status     VARCHAR(16) NOT NULL,
    latency_ms INT         NULL,
    created_at DATETIME(6) NOT NULL,
    CONSTRAINT uq_situation_report_alert UNIQUE (alert_id),
    CONSTRAINT fk_situation_report_alert FOREIGN KEY (alert_id) REFERENCES alert (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

-- 영상 연결(F13). 연결한 드론만 관제 화면에 영상이 나온다. slot(칸 번호)이 유일해 최대 연결 수를 넘지 않는다
CREATE TABLE IF NOT EXISTS video_connection (
    id               BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    drone_id         VARCHAR(32)  NOT NULL,
    slot             INT          NOT NULL,
    stream_url       VARCHAR(200) NOT NULL,
    registered_by_id BIGINT       NOT NULL,
    created_at       DATETIME(6)  NOT NULL,
    CONSTRAINT uq_video_connection_drone UNIQUE (drone_id),
    CONSTRAINT uq_video_connection_slot UNIQUE (slot),
    CONSTRAINT fk_video_connection_drone FOREIGN KEY (drone_id) REFERENCES drone (drone_id),
    CONSTRAINT fk_video_connection_registered_by FOREIGN KEY (registered_by_id) REFERENCES member (id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
