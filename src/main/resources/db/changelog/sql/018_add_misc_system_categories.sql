-- liquibase formatted sql
-- changeset annnep:018
INSERT INTO categories (name, system, type) VALUES
    ('Разное', TRUE, 'EXPENSE'),
    ('Разное', TRUE, 'INCOME');
