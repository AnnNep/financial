--liquibase formatted sql

--changeset annnep:014
ALTER TABLE categories ADD COLUMN color VARCHAR(7) NOT NULL DEFAULT '#607D8B';

UPDATE categories SET color = '#4CAF50' WHERE name = 'Продукты питания' AND system = TRUE;
UPDATE categories SET color = '#2196F3' WHERE name = 'Транспорт'        AND system = TRUE;
UPDATE categories SET color = '#9C27B0' WHERE name = 'Развлечения'      AND system = TRUE;
UPDATE categories SET color = '#F44336' WHERE name = 'Здоровье'         AND system = TRUE;
UPDATE categories SET color = '#FF9800' WHERE name = 'Одежда'           AND system = TRUE;
UPDATE categories SET color = '#3F51B5' WHERE name = 'Образование'      AND system = TRUE;
UPDATE categories SET color = '#795548' WHERE name = 'Жильё'            AND system = TRUE;
UPDATE categories SET color = '#FF5722' WHERE name = 'Рестораны и кафе' AND system = TRUE;
UPDATE categories SET color = '#00BCD4' WHERE name = 'Путешествия'      AND system = TRUE;
UPDATE categories SET color = '#8BC34A' WHERE name = 'Спорт'            AND system = TRUE;
UPDATE categories SET color = '#607D8B' WHERE name = 'Связь'            AND system = TRUE;
UPDATE categories SET color = '#E91E63' WHERE name = 'Подарки'          AND system = TRUE;

--rollback ALTER TABLE categories DROP COLUMN color;
