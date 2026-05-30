--liquibase formatted sql

--changeset annnep:009
CREATE TABLE incomes (
    id          BIGSERIAL      PRIMARY KEY,
    account_id  BIGINT         NOT NULL REFERENCES accounts(id)   ON DELETE CASCADE,
    category_id BIGINT         NOT NULL REFERENCES categories(id) ON DELETE RESTRICT,
    amount      NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    comment     TEXT,
    date        TIMESTAMP      NOT NULL DEFAULT NOW(),
    created_at  TIMESTAMP      NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_incomes_account_id  ON incomes(account_id);
CREATE INDEX idx_incomes_category_id ON incomes(category_id);
CREATE INDEX idx_incomes_date        ON incomes(date);

--rollback DROP INDEX idx_incomes_date; DROP INDEX idx_incomes_category_id; DROP INDEX idx_incomes_account_id; DROP TABLE incomes;
