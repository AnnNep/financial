--liquibase formatted sql

--changeset annnep:006
CREATE TABLE accounts (
    id         BIGSERIAL      PRIMARY KEY,
    owner_id   BIGINT         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name       VARCHAR(100)   NOT NULL,
    balance    NUMERIC(19, 2) NOT NULL DEFAULT 0,
    created_at TIMESTAMP      NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_accounts_owner_id ON accounts(owner_id);

--rollback DROP INDEX idx_accounts_owner_id; DROP TABLE accounts;
