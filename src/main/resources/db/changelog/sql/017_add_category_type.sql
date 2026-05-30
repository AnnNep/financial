-- liquibase formatted sql

-- changeset annnep:017
ALTER TABLE categories ADD COLUMN type VARCHAR(10) NOT NULL DEFAULT 'EXPENSE';

INSERT INTO categories (name, system, type) VALUES
    ('Зарплата',      TRUE, 'INCOME'),
    ('Фриланс',       TRUE, 'INCOME'),
    ('Инвестиции',    TRUE, 'INCOME'),
    ('Премия',        TRUE, 'INCOME'),
    ('Прочие доходы', TRUE, 'INCOME');
