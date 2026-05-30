-- liquibase formatted sql

-- changeset annnep:015
CREATE TABLE transfers
(
    id              BIGSERIAL PRIMARY KEY,
    from_account_id BIGINT         NOT NULL REFERENCES accounts (id),
    to_account_id   BIGINT         NOT NULL REFERENCES accounts (id),
    amount          NUMERIC(19, 2) NOT NULL,
    comment         TEXT,
    date            TIMESTAMP      NOT NULL,
    created_at      TIMESTAMP      NOT NULL
);
