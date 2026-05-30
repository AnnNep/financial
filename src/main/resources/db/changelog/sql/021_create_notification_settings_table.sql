--liquibase formatted sql

--changeset annnep:021
CREATE TABLE notification_settings (
    id                         BIGSERIAL PRIMARY KEY,
    user_id                    BIGINT    NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    enabled                    BOOLEAN   NOT NULL DEFAULT TRUE,
    reminder_time              TIME      NOT NULL DEFAULT '20:00',
    streak_reminders           BOOLEAN   NOT NULL DEFAULT TRUE,
    achievement_notifications  BOOLEAN   NOT NULL DEFAULT TRUE,
    friend_notifications       BOOLEAN   NOT NULL DEFAULT TRUE
);
