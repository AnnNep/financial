--liquibase formatted sql

--changeset annnep:008
CREATE TABLE expenses (
    id          BIGSERIAL      PRIMARY KEY,
    account_id  BIGINT         NOT NULL REFERENCES accounts(id)   ON DELETE CASCADE,
    category_id BIGINT         NOT NULL REFERENCES categories(id) ON DELETE RESTRICT,
    amount      NUMERIC(19, 2) NOT NULL CHECK (amount > 0),
    comment     TEXT,
    date        TIMESTAMP      NOT NULL DEFAULT NOW(),
    created_at  TIMESTAMP      NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_expenses_account_id  ON expenses(account_id);
CREATE INDEX idx_expenses_category_id ON expenses(category_id);
CREATE INDEX idx_expenses_date        ON expenses(date);

--rollback DROP INDEX idx_expenses_date; DROP INDEX idx_expenses_category_id; DROP INDEX idx_expenses_account_id; DROP TABLE expenses;
