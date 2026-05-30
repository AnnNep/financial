--liquibase formatted sql

--changeset annnep:012
CREATE TABLE user_streaks (
    user_id            BIGINT  PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    current_streak     INTEGER NOT NULL DEFAULT 0,
    last_activity_date DATE,
    streak_reset_count INTEGER NOT NULL DEFAULT 0
);

--rollback DROP TABLE user_streaks;
