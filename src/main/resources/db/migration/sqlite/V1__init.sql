-- DailyQuests — V1__init.sql (SQLite)
-- Отдельный диалект: нет AUTO_INCREMENT, нет ENGINE, TINYINT → INTEGER

CREATE TABLE IF NOT EXISTS dq_player_streaks (
    uuid             TEXT    NOT NULL PRIMARY KEY,
    current_streak   INTEGER NOT NULL DEFAULT 0,
    longest_streak   INTEGER NOT NULL DEFAULT 0,
    last_login_date  TEXT             DEFAULT NULL, -- ISO-8601: YYYY-MM-DD
    grace_used       INTEGER NOT NULL DEFAULT 0,    -- 0 = false, 1 = true
    updated_at       TEXT    NOT NULL DEFAULT (datetime('now'))
);

CREATE TABLE IF NOT EXISTS dq_player_quests (
    id              INTEGER NOT NULL PRIMARY KEY AUTOINCREMENT,
    uuid            TEXT    NOT NULL,
    quest_id        TEXT    NOT NULL,
    quest_type      TEXT    NOT NULL, -- 'daily' | 'weekly'
    progress        INTEGER NOT NULL DEFAULT 0,
    target          INTEGER NOT NULL,
    status          TEXT    NOT NULL DEFAULT 'active', -- active|completed|claimed|expired
    assigned_date   TEXT    NOT NULL,                  -- ISO-8601
    completed_at    TEXT             DEFAULT NULL,
    claimed_at      TEXT             DEFAULT NULL
);

CREATE INDEX IF NOT EXISTS idx_dq_quests_uuid_date   ON dq_player_quests (uuid, assigned_date);
CREATE INDEX IF NOT EXISTS idx_dq_quests_uuid_status ON dq_player_quests (uuid, status);

CREATE TABLE IF NOT EXISTS dq_streak_milestones_claimed (
    uuid            TEXT    NOT NULL,
    milestone_days  INTEGER NOT NULL,
    claimed_at      TEXT    NOT NULL DEFAULT (datetime('now')),
    PRIMARY KEY (uuid, milestone_days)
);
