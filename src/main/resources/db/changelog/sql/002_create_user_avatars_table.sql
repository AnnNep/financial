--liquibase formatted sql

--changeset annnep:002
CREATE TABLE user_avatars (
    user_id       BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    data          BYTEA        NOT NULL,
    content_type  VARCHAR(100) NOT NULL,
    filename      VARCHAR(255),
    file_size     BIGINT       NOT NULL,
    uploaded_at   TIMESTAMP    NOT NULL DEFAULT NOW()
);

--rollback DROP TABLE user_avatars;
