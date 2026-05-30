--liquibase formatted sql

--changeset annnep:005
CREATE TABLE friendships (
    id         BIGSERIAL PRIMARY KEY,
    owner_id   BIGINT    NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    friend_id  BIGINT    NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    favorite   BOOLEAN   NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT unique_friendship  UNIQUE (owner_id, friend_id),
    CONSTRAINT no_self_friendship CHECK  (owner_id <> friend_id)
);

CREATE INDEX idx_friendships_owner_id ON friendships(owner_id);

--rollback DROP INDEX idx_friendships_owner_id; DROP TABLE friendships;
