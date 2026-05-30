--liquibase formatted sql

--changeset annnep:011
CREATE TABLE user_achievements (
    id             BIGSERIAL PRIMARY KEY,
    user_id        BIGINT    NOT NULL REFERENCES users(id)        ON DELETE CASCADE,
    achievement_id BIGINT    NOT NULL REFERENCES achievements(id) ON DELETE CASCADE,
    granted_at     TIMESTAMP NOT NULL DEFAULT NOW(),
    UNIQUE (user_id, achievement_id)
);

CREATE INDEX idx_user_achievements_user_id ON user_achievements(user_id);

--rollback DROP INDEX idx_user_achievements_user_id; DROP TABLE user_achievements;
