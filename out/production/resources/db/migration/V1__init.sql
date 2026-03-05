-- DailyQuests — V1__init.sql (MySQL)
-- Flyway 12.x применяет при первом запуске

CREATE TABLE IF NOT EXISTS dq_player_streaks (
    uuid             VARCHAR(36)  NOT NULL PRIMARY KEY,
    current_streak   INT          NOT NULL DEFAULT 0,
    longest_streak   INT          NOT NULL DEFAULT 0,
    last_login_date  DATE                  DEFAULT NULL, -- для дедупликации входов
    grace_used       TINYINT(1)   NOT NULL DEFAULT 0,
    updated_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS dq_player_quests (
    id              BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    uuid            VARCHAR(36)  NOT NULL,
    quest_id        VARCHAR(64)  NOT NULL,
    quest_type      ENUM('daily','weekly') NOT NULL,
    progress        INT          NOT NULL DEFAULT 0,
    target          INT          NOT NULL,
    status          ENUM('active','completed','claimed','expired') NOT NULL DEFAULT 'active',
    assigned_date   DATE         NOT NULL,
    completed_at    TIMESTAMP             DEFAULT NULL,
    claimed_at      TIMESTAMP             DEFAULT NULL,
    INDEX idx_uuid_date  (uuid, assigned_date),
    INDEX idx_uuid_status (uuid, status)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS dq_streak_milestones_claimed (
    uuid            VARCHAR(36)  NOT NULL,
    milestone_days  INT          NOT NULL,
    claimed_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (uuid, milestone_days)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
