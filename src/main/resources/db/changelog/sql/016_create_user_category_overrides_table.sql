-- liquibase formatted sql

-- changeset annnep:016
CREATE TABLE user_category_overrides
(
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    category_id BIGINT       NOT NULL REFERENCES categories (id) ON DELETE CASCADE,
    name        VARCHAR(100),
    color       VARCHAR(7),
    UNIQUE (user_id, category_id)
);
