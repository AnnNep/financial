-- liquibase formatted sql

-- changeset annnep:019
-- comment: Seed test user (testuser / Test1234) with accounts, categories, expenses, incomes, transfers, friends

-- ─── 1. USERS ─────────────────────────────────────────────────────────────────
-- testuser  password: Test1234
-- alex_friend  password: Friend1234
-- maria_friend password: Friend1234
INSERT INTO users (username, email, password, role, first_name, last_name, enabled, created_at) VALUES
    ('testuser',     'testuser@example.com',  '$2y$10$7MAHE8C4pIx36wJ/7vuje.bPwURcDMm7NMIa8wkLX7BqOhiltA71.', 'USER', 'Иван',    'Петров',  TRUE, '2025-10-01 10:00:00'),
    ('alex_friend',  'alex@example.com',      '$2y$10$Zi/oyhpFTq70sbEH.vNF3u3GrCNPMFzi/zsBov9WrceVE.GenhS22', 'USER', 'Алексей', 'Смирнов', TRUE, '2025-10-05 11:00:00'),
    ('maria_friend', 'maria@example.com',     '$2y$10$GxcbCPZnU6uG86nHbj6E.ORMN07w3WvzRZf./31R6cmWydh22ZYoW', 'USER', 'Мария',   'Иванова', TRUE, '2025-10-10 12:00:00');

-- ─── 2. ACCOUNTS ──────────────────────────────────────────────────────────────
-- testuser: 3 accounts; final balances reflect all transactions below
--   Основной счёт:       473 500 income − 116 297 expenses − 150 000 out-transfers + 5 000 in-transfers = 212 203
--   Сберегательный счёт:  27 500 income +  150 000 in-transfers −  20 000 out-transfers             = 157 500
--   Карта Тинькофф:       20 000 in-transfers − 5 000 out-transfers − 2 050 expenses                =  12 950
INSERT INTO accounts (owner_id, name, balance, created_at)
SELECT id, 'Основной счёт',        212203.00, '2025-10-01 10:00:00'::TIMESTAMP FROM users WHERE username = 'testuser'
UNION ALL
SELECT id, 'Сберегательный счёт', 157500.00, '2025-10-01 10:00:00'::TIMESTAMP FROM users WHERE username = 'testuser'
UNION ALL
SELECT id, 'Карта Тинькофф',       12950.00, '2025-10-01 10:00:00'::TIMESTAMP FROM users WHERE username = 'testuser'
UNION ALL
SELECT id, 'Основной счёт',        75000.00, '2025-10-05 11:00:00'::TIMESTAMP FROM users WHERE username = 'alex_friend'
UNION ALL
SELECT id, 'Основной счёт',        55000.00, '2025-10-10 12:00:00'::TIMESTAMP FROM users WHERE username = 'maria_friend';

-- ─── 3. CUSTOM CATEGORIES (testuser) ─────────────────────────────────────────
INSERT INTO categories (name, system, owner_id, type, color, created_at)
SELECT 'Кофейня',           FALSE, id, 'EXPENSE', '#8B4513', '2025-10-02 10:00:00'::TIMESTAMP FROM users WHERE username = 'testuser'
UNION ALL
SELECT 'Домашние животные', FALSE, id, 'EXPENSE', '#FF8C00', '2025-10-02 10:00:00'::TIMESTAMP FROM users WHERE username = 'testuser'
UNION ALL
SELECT 'Онлайн-подписки',   FALSE, id, 'EXPENSE', '#6A0DAD', '2025-10-02 10:00:00'::TIMESTAMP FROM users WHERE username = 'testuser'
UNION ALL
SELECT 'Подработка',        FALSE, id, 'INCOME',  '#2E8B57', '2025-10-02 10:00:00'::TIMESTAMP FROM users WHERE username = 'testuser'
UNION ALL
SELECT 'Кэшбэк',            FALSE, id, 'INCOME',  '#FFD700', '2025-10-02 10:00:00'::TIMESTAMP FROM users WHERE username = 'testuser';

-- ─── 4. INCOMES ───────────────────────────────────────────────────────────────
INSERT INTO incomes (account_id, category_id, amount, comment, date, created_at)
VALUES
    -- December 2025
    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Зарплата' AND system = TRUE),
     90000.00, 'Зарплата декабрь', '2025-12-01 09:00:00', '2025-12-01 09:00:00'),

    -- January 2026
    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Зарплата' AND system = TRUE),
     95000.00, 'Зарплата январь', '2026-01-01 09:00:00', '2026-01-01 09:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Сберегательный счёт'),
     (SELECT id FROM categories WHERE name = 'Инвестиции' AND system = TRUE),
     15000.00, 'Дивиденды январь', '2026-01-05 12:00:00', '2026-01-05 12:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Фриланс' AND system = TRUE),
     25000.00, 'Проект по разработке сайта', '2026-01-15 14:00:00', '2026-01-15 14:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT c.id FROM categories c JOIN users u ON c.owner_id = u.id WHERE u.username = 'testuser' AND c.name = 'Кэшбэк'),
     1500.00, 'Кэшбэк за январь', '2026-01-20 10:00:00', '2026-01-20 10:00:00'),

    -- February 2026
    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Зарплата' AND system = TRUE),
     95000.00, 'Зарплата февраль', '2026-02-01 09:00:00', '2026-02-01 09:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Сберегательный счёт'),
     (SELECT id FROM categories WHERE name = 'Инвестиции' AND system = TRUE),
     12500.00, 'Дивиденды февраль', '2026-02-05 12:00:00', '2026-02-05 12:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Фриланс' AND system = TRUE),
     18000.00, 'Верстка корпоративного сайта', '2026-02-10 16:00:00', '2026-02-10 16:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Премия' AND system = TRUE),
     30000.00, 'Квартальная премия', '2026-02-20 09:00:00', '2026-02-20 09:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT c.id FROM categories c JOIN users u ON c.owner_id = u.id WHERE u.username = 'testuser' AND c.name = 'Кэшбэк'),
     2200.00, 'Кэшбэк за февраль', '2026-02-20 10:00:00', '2026-02-20 10:00:00'),

    -- March 2026
    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Зарплата' AND system = TRUE),
     95000.00, 'Зарплата март', '2026-03-01 09:00:00', '2026-03-01 09:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Фриланс' AND system = TRUE),
     20000.00, 'Консультации по безопасности', '2026-03-05 15:00:00', '2026-03-05 15:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT c.id FROM categories c JOIN users u ON c.owner_id = u.id WHERE u.username = 'testuser' AND c.name = 'Кэшбэк'),
     1800.00, 'Кэшбэк за март', '2026-03-20 10:00:00', '2026-03-20 10:00:00');

-- ─── 5. EXPENSES ──────────────────────────────────────────────────────────────
INSERT INTO expenses (account_id, category_id, amount, comment, date, created_at)
VALUES
    -- January 2026 — Основной счёт (12 записей)
    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Продукты питания' AND system = TRUE),
     3500.00, 'Пятёрочка', '2026-01-02 18:00:00', '2026-01-02 18:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Транспорт' AND system = TRUE),
     1200.00, 'Такси + метро', '2026-01-03 09:00:00', '2026-01-03 09:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Рестораны и кафе' AND system = TRUE),
     2800.00, 'Ужин с другом', '2026-01-06 20:00:00', '2026-01-06 20:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Здоровье' AND system = TRUE),
     5500.00, 'Визит к стоматологу', '2026-01-08 11:00:00', '2026-01-08 11:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Продукты питания' AND system = TRUE),
     4200.00, 'ВкусВилл', '2026-01-09 19:00:00', '2026-01-09 19:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Одежда' AND system = TRUE),
     8900.00, 'Зимняя куртка', '2026-01-12 15:00:00', '2026-01-12 15:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Связь' AND system = TRUE),
     750.00, 'Мобильный тариф январь', '2026-01-15 10:00:00', '2026-01-15 10:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT c.id FROM categories c JOIN users u ON c.owner_id = u.id WHERE u.username = 'testuser' AND c.name = 'Онлайн-подписки'),
     1299.00, 'Яндекс Плюс + Spotify', '2026-01-20 12:00:00', '2026-01-20 12:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT c.id FROM categories c JOIN users u ON c.owner_id = u.id WHERE u.username = 'testuser' AND c.name = 'Кофейня'),
     450.00, 'Капучино + круассан', '2026-01-22 08:30:00', '2026-01-22 08:30:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Продукты питания' AND system = TRUE),
     3900.00, 'Магнит', '2026-01-25 17:00:00', '2026-01-25 17:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Транспорт' AND system = TRUE),
     1500.00, 'Яндекс Go', '2026-01-28 19:30:00', '2026-01-28 19:30:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Рестораны и кафе' AND system = TRUE),
     3200.00, 'Пицца с коллегами', '2026-01-30 13:00:00', '2026-01-30 13:00:00'),

    -- February 2026 — Основной счёт (11 записей)
    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Продукты питания' AND system = TRUE),
     4100.00, 'Перекрёсток', '2026-02-03 18:30:00', '2026-02-03 18:30:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Транспорт' AND system = TRUE),
     1300.00, 'Метро + автобус', '2026-02-05 08:00:00', '2026-02-05 08:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Развлечения' AND system = TRUE),
     2500.00, 'Кино с Марией', '2026-02-07 20:00:00', '2026-02-07 20:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Здоровье' AND system = TRUE),
     3800.00, 'Аптека', '2026-02-10 11:00:00', '2026-02-10 11:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Рестораны и кафе' AND system = TRUE),
     4500.00, 'День Святого Валентина', '2026-02-14 20:30:00', '2026-02-14 20:30:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Связь' AND system = TRUE),
     750.00, 'Мобильный тариф февраль', '2026-02-15 10:00:00', '2026-02-15 10:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Одежда' AND system = TRUE),
     6700.00, 'Джинсы и свитер', '2026-02-17 15:00:00', '2026-02-17 15:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT c.id FROM categories c JOIN users u ON c.owner_id = u.id WHERE u.username = 'testuser' AND c.name = 'Кофейня'),
     380.00, 'Латте', '2026-02-19 09:00:00', '2026-02-19 09:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT c.id FROM categories c JOIN users u ON c.owner_id = u.id WHERE u.username = 'testuser' AND c.name = 'Онлайн-подписки'),
     1299.00, 'Яндекс Плюс + Spotify', '2026-02-20 12:00:00', '2026-02-20 12:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Продукты питания' AND system = TRUE),
     3700.00, 'ВкусВилл + доставка', '2026-02-22 17:00:00', '2026-02-22 17:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Жильё' AND system = TRUE),
     25000.00, 'Аренда квартиры', '2026-02-25 10:00:00', '2026-02-25 10:00:00'),

    -- March 2026 — Основной счёт (11 записей)
    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Продукты питания' AND system = TRUE),
     4500.00, 'Лента', '2026-03-01 17:30:00', '2026-03-01 17:30:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Транспорт' AND system = TRUE),
     1800.00, 'Такси в аэропорт', '2026-03-04 05:00:00', '2026-03-04 05:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Рестораны и кафе' AND system = TRUE),
     2900.00, 'Бизнес-ланч', '2026-03-07 13:00:00', '2026-03-07 13:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Здоровье' AND system = TRUE),
     2200.00, 'Витамины и БАДы', '2026-03-10 11:00:00', '2026-03-10 11:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT c.id FROM categories c JOIN users u ON c.owner_id = u.id WHERE u.username = 'testuser' AND c.name = 'Кофейня'),
     520.00, 'Флэт уайт', '2026-03-12 09:30:00', '2026-03-12 09:30:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Продукты питания' AND system = TRUE),
     3800.00, 'Самокат доставка', '2026-03-15 18:00:00', '2026-03-15 18:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Связь' AND system = TRUE),
     750.00, 'Мобильный тариф март', '2026-03-15 10:00:00', '2026-03-15 10:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT c.id FROM categories c JOIN users u ON c.owner_id = u.id WHERE u.username = 'testuser' AND c.name = 'Онлайн-подписки'),
     1299.00, 'Яндекс Плюс + Spotify', '2026-03-20 12:00:00', '2026-03-20 12:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Развлечения' AND system = TRUE),
     3600.00, 'Концерт в Крокус', '2026-03-22 19:00:00', '2026-03-22 19:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT c.id FROM categories c JOIN users u ON c.owner_id = u.id WHERE u.username = 'testuser' AND c.name = 'Домашние животные'),
     2800.00, 'Корм и игрушки для кота', '2026-03-25 14:00:00', '2026-03-25 14:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT id FROM categories WHERE name = 'Транспорт' AND system = TRUE),
     900.00, 'Метро (месячный)', '2026-03-27 08:00:00', '2026-03-27 08:00:00'),

    -- Карта Тинькофф (3 расхода)
    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Карта Тинькофф'),
     (SELECT id FROM categories WHERE name = 'Продукты питания' AND system = TRUE),
     1200.00, 'Магазин у дома', '2026-01-20 19:00:00', '2026-01-20 19:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Карта Тинькофф'),
     (SELECT c.id FROM categories c JOIN users u ON c.owner_id = u.id WHERE u.username = 'testuser' AND c.name = 'Кофейня'),
     350.00, 'Американо', '2026-02-14 08:00:00', '2026-02-14 08:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Карта Тинькофф'),
     (SELECT id FROM categories WHERE name = 'Транспорт' AND system = TRUE),
     500.00, 'Каршеринг', '2026-03-01 14:00:00', '2026-03-01 14:00:00');

-- ─── 6. TRANSFERS ─────────────────────────────────────────────────────────────
INSERT INTO transfers (from_account_id, to_account_id, amount, comment, date, created_at)
VALUES
    -- Основной → Сберегательный (ежемесячные накопления)
    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Сберегательный счёт'),
     50000.00, 'Пополнение накоплений январь', '2026-01-10 10:00:00', '2026-01-10 10:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Сберегательный счёт'),
     50000.00, 'Пополнение накоплений февраль', '2026-02-10 10:00:00', '2026-02-10 10:00:00'),

    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     (SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Сберегательный счёт'),
     50000.00, 'Пополнение накоплений март', '2026-03-10 10:00:00', '2026-03-10 10:00:00'),

    -- Сберегательный → Карта Тинькофф (на текущие расходы)
    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Сберегательный счёт'),
     (SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Карта Тинькофф'),
     20000.00, 'На расходы по карте', '2026-01-25 12:00:00', '2026-01-25 12:00:00'),

    -- Карта → Основной (возврат излишков)
    ((SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Карта Тинькофф'),
     (SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser' AND a.name = 'Основной счёт'),
     5000.00, 'Возврат остатка', '2026-02-28 15:00:00', '2026-02-28 15:00:00');

-- ─── 7. FRIENDSHIPS ───────────────────────────────────────────────────────────
INSERT INTO friendships (owner_id, friend_id, favorite, created_at)
SELECT u1.id, u2.id, TRUE,  '2025-11-01 10:00:00'::TIMESTAMP FROM users u1, users u2 WHERE u1.username = 'testuser'     AND u2.username = 'alex_friend'
UNION ALL
SELECT u1.id, u2.id, FALSE, '2025-11-01 10:00:00'::TIMESTAMP FROM users u1, users u2 WHERE u1.username = 'alex_friend'  AND u2.username = 'testuser'
UNION ALL
SELECT u1.id, u2.id, FALSE, '2025-12-15 10:00:00'::TIMESTAMP FROM users u1, users u2 WHERE u1.username = 'testuser'     AND u2.username = 'maria_friend'
UNION ALL
SELECT u1.id, u2.id, FALSE, '2025-12-15 10:00:00'::TIMESTAMP FROM users u1, users u2 WHERE u1.username = 'maria_friend' AND u2.username = 'testuser';

-- ─── 8. STREAKS ───────────────────────────────────────────────────────────────
INSERT INTO user_streaks (user_id, current_streak, last_activity_date, streak_reset_count)
SELECT id, 14, CURRENT_DATE, 2 FROM users WHERE username = 'testuser'
UNION ALL
SELECT id,  5, CURRENT_DATE, 0 FROM users WHERE username = 'alex_friend'
UNION ALL
SELECT id,  3, CURRENT_DATE, 0 FROM users WHERE username = 'maria_friend';

-- ─── 9. ACHIEVEMENTS ─────────────────────────────────────────────────────────
INSERT INTO user_achievements (user_id, achievement_id, granted_at)
SELECT u.id, a.id, '2025-10-01 10:00:00'::TIMESTAMP FROM users u, achievements a WHERE u.username = 'testuser'     AND a.name = 'Первый шаг'
UNION ALL
SELECT u.id, a.id, '2026-01-02 18:00:00'::TIMESTAMP FROM users u, achievements a WHERE u.username = 'testuser'     AND a.name = 'Первый расход'
UNION ALL
SELECT u.id, a.id, '2026-01-01 09:00:00'::TIMESTAMP FROM users u, achievements a WHERE u.username = 'testuser'     AND a.name = 'Первый доход'
UNION ALL
SELECT u.id, a.id, '2025-11-01 10:00:00'::TIMESTAMP FROM users u, achievements a WHERE u.username = 'testuser'     AND a.name = 'Первый друг'
UNION ALL
SELECT u.id, a.id, '2026-03-27 08:00:00'::TIMESTAMP FROM users u, achievements a WHERE u.username = 'testuser'     AND a.name = 'Постоянный плательщик'
UNION ALL
SELECT u.id, a.id, '2026-02-10 16:00:00'::TIMESTAMP FROM users u, achievements a WHERE u.username = 'testuser'     AND a.name = 'Накопитель'
UNION ALL
SELECT u.id, a.id, '2026-02-14 20:30:00'::TIMESTAMP FROM users u, achievements a WHERE u.username = 'testuser'     AND a.name = 'Любитель ресторанов и кафе'
UNION ALL
SELECT u.id, a.id, '2026-02-25 10:00:00'::TIMESTAMP FROM users u, achievements a WHERE u.username = 'testuser'     AND a.name = 'Мастер категорий'
UNION ALL
SELECT u.id, a.id, '2025-10-05 11:00:00'::TIMESTAMP FROM users u, achievements a WHERE u.username = 'alex_friend'  AND a.name = 'Первый шаг'
UNION ALL
SELECT u.id, a.id, '2025-10-10 12:00:00'::TIMESTAMP FROM users u, achievements a WHERE u.username = 'maria_friend' AND a.name = 'Первый шаг';

-- rollback DELETE FROM user_achievements WHERE user_id IN (SELECT id FROM users WHERE username IN ('testuser','alex_friend','maria_friend'));
-- rollback DELETE FROM user_streaks WHERE user_id IN (SELECT id FROM users WHERE username IN ('testuser','alex_friend','maria_friend'));
-- rollback DELETE FROM friendships WHERE owner_id IN (SELECT id FROM users WHERE username IN ('testuser','alex_friend','maria_friend'));
-- rollback DELETE FROM transfers WHERE from_account_id IN (SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username = 'testuser');
-- rollback DELETE FROM expenses WHERE account_id IN (SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username IN ('testuser','alex_friend','maria_friend'));
-- rollback DELETE FROM incomes WHERE account_id IN (SELECT a.id FROM accounts a JOIN users u ON a.owner_id = u.id WHERE u.username IN ('testuser','alex_friend','maria_friend'));
-- rollback DELETE FROM categories WHERE owner_id IN (SELECT id FROM users WHERE username = 'testuser');
-- rollback DELETE FROM accounts WHERE owner_id IN (SELECT id FROM users WHERE username IN ('testuser','alex_friend','maria_friend'));
-- rollback DELETE FROM users WHERE username IN ('testuser','alex_friend','maria_friend');
