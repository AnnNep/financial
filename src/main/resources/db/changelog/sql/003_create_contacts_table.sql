--liquibase formatted sql

--changeset annnep:003
CREATE TABLE contacts (
    id         BIGSERIAL    PRIMARY KEY,
    owner_id   BIGINT       NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    first_name VARCHAR(100) NOT NULL,
    last_name  VARCHAR(100),
    phone      VARCHAR(50),
    email      VARCHAR(100),
    favorite   BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_contacts_owner_id ON contacts(owner_id);

--rollback DROP INDEX idx_contacts_owner_id; DROP TABLE contacts;
