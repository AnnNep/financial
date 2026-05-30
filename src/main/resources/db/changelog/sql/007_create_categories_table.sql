--liquibase formatted sql

--changeset annnep:007
CREATE TABLE categories (
    id         BIGSERIAL    PRIMARY KEY,
    name       VARCHAR(100) NOT NULL,
    system     BOOLEAN      NOT NULL DEFAULT FALSE,
    owner_id   BIGINT       REFERENCES users(id) ON DELETE CASCADE,
    created_at TIMESTAMP    NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_category_owner CHECK (
        (system = TRUE  AND owner_id IS NULL) OR
        (system = FALSE AND owner_id IS NOT NULL)
    )
);

CREATE INDEX idx_categories_owner_id ON categories(owner_id);

INSERT INTO categories (name, system) VALUES
    ('Продукты питания', TRUE),
    ('Транспорт',        TRUE),
    ('Развлечения',      TRUE),
    ('Здоровье',         TRUE),
    ('Одежда',           TRUE),
    ('Образование',      TRUE),
    ('Жильё',            TRUE),
    ('Рестораны и кафе', TRUE),
    ('Путешествия',      TRUE),
    ('Спорт',            TRUE),
    ('Связь',            TRUE),
    ('Подарки',          TRUE);

--rollback DELETE FROM categories WHERE system = TRUE; DROP INDEX idx_categories_owner_id; DROP TABLE categories;
