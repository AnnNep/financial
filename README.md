# Financial App — Backend API

REST API для Android-приложения личных финансов. Написан на Java 21 + Spring Boot 4.

---

## Содержание

- [Возможности](#возможности)
- [Технологии](#технологии)
- [Быстрый старт](#быстрый-старт)
- [Конфигурация](#конфигурация)
- [API](#api)
- [Аутентификация](#аутентификация)
- [Роли и права](#роли-и-права)
- [Система достижений](#система-достижений)
- [Страйк](#страйк)
- [Структура проекта](#структура-проекта)
- [Тесты](#тесты)

---

## Возможности

| Модуль | Описание |
|---|---|
| **Auth** | Регистрация и вход через JWT |
| **Профиль** | Аватар, имя, публичный профиль |
| **Счета** | Множество счетов в RUB, суммарный баланс |
| **Расходы** | Привязаны к счёту и категории, баланс уменьшается автоматически |
| **Доходы** | Привязаны к счёту и категории, баланс увеличивается автоматически |
| **Категории** | Системные (12 штук) + пользовательские |
| **Контакты** | Личная адресная книга с избранными |
| **Друзья** | Соцсвязи между пользователями; просмотр профиля, страйка, достижений друга |
| **Страйк** | Счётчик дней непрерывного ведения финансов |
| **Достижения** | 18 достижений, выдаются автоматически системой или вручную администратором |

---

## Технологии

- **Java 21**
- **Spring Boot 4.0.4** — Web, Security, Data JPA, Validation
- **PostgreSQL** — основная база данных
- **Liquibase** — миграции схемы (pure SQL)
- **Hibernate 6** — ORM
- **jjwt 0.12.6** — JWT-токены
- **SpringDoc OpenAPI 3.0.2** — авто-генерация Swagger UI
- **Lombok** — снижение бойлерплейта
- **JUnit 5 + Testcontainers** — интеграционные тесты с реальной БД

---

## Быстрый старт

### Требования

| Инструмент | Версия |
|---|---|
| Java | **21** |
| Docker | любая актуальная |
| Maven | встроен через `mvnw` |

> **Windows / IntelliJ:** если в PATH стоит Java не 21-й версии, добавляй префикс:
> ```bash
> JAVA_HOME="/c/Program Files/JetBrains/IntelliJIdea2025.2/jbr" ./mvnw <goal>
> ```

### 1. Запусти PostgreSQL

```bash
docker run -d \
  --name financial-db \
  -e POSTGRES_DB=financial \
  -e POSTGRES_USER=financial \
  -e POSTGRES_PASSWORD=financial \
  -p 5432:5432 \
  postgres:16
```

### 2. Запусти приложение

```bash
./mvnw spring-boot:run
```

Приложение поднимется на **http://localhost:8080**

### 3. Открой Swagger UI

```
http://localhost:8080/swagger-ui.html
```

Здесь можно протестировать все эндпоинты прямо в браузере.

---

## Конфигурация

Все параметры имеют дефолты для локальной разработки. Переопределяются через переменные окружения:

| Переменная | Дефолт | Описание |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/financial` | JDBC URL |
| `DB_USER` | `financial` | Пользователь БД |
| `DB_PASSWORD` | `financial` | Пароль БД |
| `JWT_SECRET` | *(base64 строка)* | Секрет для подписи JWT |
| `JWT_EXPIRATION` | `86400000` | Время жизни токена в мс (24 ч) |

Пример запуска с кастомными настройками:

```bash
DB_URL=jdbc:postgresql://myhost:5432/fin \
DB_USER=admin \
DB_PASSWORD=secret \
./mvnw spring-boot:run
```

---

## API

Базовый URL: `http://localhost:8080`

Полная интерактивная документация: [`/swagger-ui.html`](http://localhost:8080/swagger-ui.html)

### Аутентификация

| Метод | Путь | Описание |
|---|---|---|
| `POST` | `/auth/register` | Регистрация (JSON или multipart с аватаром) |
| `POST` | `/auth/login` | Вход, возвращает JWT-токен |

### Пользователи и профили

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/api/users/me` | Мой профиль |
| `GET` | `/api/users/{id}` | Публичный профиль пользователя |
| `GET` | `/api/users/{id}/avatar` | Аватар пользователя (публичный) |
| `POST` | `/api/users/{id}/avatar` | Загрузить / заменить аватар |
| `DELETE` | `/api/users/{id}/avatar` | Удалить аватар |

### Счета

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/api/accounts` | Список своих счетов |
| `GET` | `/api/accounts/total` | Суммарный баланс всех счетов |
| `GET` | `/api/accounts/{id}` | Счёт по ID |
| `POST` | `/api/accounts` | Создать счёт |
| `PATCH` | `/api/accounts/{id}/name` | Переименовать счёт |
| `PATCH` | `/api/accounts/{id}/balance` | Установить баланс |
| `DELETE` | `/api/accounts/{id}` | Удалить счёт |

### Расходы

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/api/expenses` | Список расходов (с фильтрами) |
| `GET` | `/api/expenses/{id}` | Расход по ID |
| `POST` | `/api/expenses` | Создать расход — **баланс счёта уменьшается** |
| `PUT` | `/api/expenses/{id}` | Обновить расход |
| `DELETE` | `/api/expenses/{id}` | Удалить расход — **баланс счёта восстанавливается** |

**Фильтры** для `GET /api/expenses` (все опциональны, комбинируются):

| Параметр | Тип | Описание |
|---|---|---|
| `accountId` | Long | По счёту |
| `categoryId` | Long | По категории |
| `date` | `yyyy-MM-dd` | Конкретная дата |
| `dateFrom` | `yyyy-MM-dd` | Начало диапазона |
| `dateTo` | `yyyy-MM-dd` | Конец диапазона |
| `amountFrom` | Decimal | Минимальная сумма |
| `amountTo` | Decimal | Максимальная сумма |

### Доходы

Аналогично расходам, но создание **увеличивает** баланс счёта:

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/api/incomes` | Список доходов (с фильтрами, те же параметры) |
| `GET` | `/api/incomes/{id}` | Доход по ID |
| `POST` | `/api/incomes` | Создать доход — **баланс счёта увеличивается** |
| `PUT` | `/api/incomes/{id}` | Обновить доход |
| `DELETE` | `/api/incomes/{id}` | Удалить доход — **баланс счёта уменьшается** |

### Категории

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/api/categories` | Все категории (системные + свои) |
| `GET` | `/api/categories/{id}` | Категория по ID |
| `POST` | `/api/categories` | Создать пользовательскую категорию |
| `PUT` | `/api/categories/{id}` | Переименовать свою категорию |
| `DELETE` | `/api/categories/{id}` | Удалить свою категорию |

Системные категории: Продукты питания, Транспорт, Развлечения, Здоровье, Одежда, Образование, Жильё, Рестораны и кафе, Путешествия, Спорт, Связь, Подарки.

### Контакты

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/api/contacts` | Список контактов (`?firstName=&lastName=`) |
| `GET` | `/api/contacts/{id}` | Контакт по ID |
| `POST` | `/api/contacts` | Создать контакт |
| `PUT` | `/api/contacts/{id}` | Обновить контакт |
| `DELETE` | `/api/contacts/{id}` | Удалить контакт |
| `PATCH` | `/api/contacts/{id}/favorite` | Добавить / убрать из избранного |

### Друзья

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/api/friends` | Список друзей (`?firstName=&lastName=`) |
| `GET` | `/api/friends/{id}` | Связь по ID |
| `POST` | `/api/friends` | Добавить друга (`{"userId": 42}`) |
| `DELETE` | `/api/friends/{id}` | Удалить друга |
| `PATCH` | `/api/friends/{id}/favorite` | Добавить / убрать из избранного |

### Страйк

| Метод | Путь | Описание |
|---|---|---|
| `GET` | `/api/users/{userId}/streak` | Страйк пользователя (виден всем) |

### Достижения

| Метод | Путь | Доступ | Описание |
|---|---|---|---|
| `GET` | `/api/achievements` | все | Список всех достижений |
| `GET` | `/api/achievements/{id}` | все | Достижение по ID |
| `GET` | `/api/achievements/{id}/image` | все | Картинка достижения |
| `POST` | `/api/achievements` | **admin** | Создать достижение |
| `PUT` | `/api/achievements/{id}` | **admin** | Обновить достижение |
| `DELETE` | `/api/achievements/{id}` | **admin** | Удалить достижение |
| `POST` | `/api/achievements/{id}/image` | **admin** | Загрузить картинку |
| `GET` | `/api/users/{userId}/achievements` | все | Достижения пользователя |
| `POST` | `/api/users/{userId}/achievements/{achievementId}` | **admin** | Выдать достижение |
| `DELETE` | `/api/users/{userId}/achievements/{achievementId}` | **admin** | Отозвать достижение |

---

## Аутентификация

Все эндпоинты (кроме `/auth/**` и `GET /api/users/*/avatar`) требуют JWT-токен в заголовке:

```
Authorization: Bearer <token>
```

### Регистрация

```bash
curl -X POST http://localhost:8080/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"ivan","email":"ivan@example.com","password":"secret"}'
```

Ответ:
```json
{ "token": "eyJhbGc...", "username": "ivan" }
```

### Вход

```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"ivan","password":"secret"}'
```

---

## Роли и права

| Роль | Описание |
|---|---|
| `USER` | Стандартная роль, выдаётся при регистрации |
| `ADMIN` | Может управлять достижениями и выдавать их пользователям |

Роль меняется напрямую в БД (эндпоинт смены роли не предусмотрен):

```sql
UPDATE users SET role = 'ADMIN' WHERE username = 'ivan';
```

---

## Система достижений

Достижения выдаются **единоразово** автоматически при наступлении условия.

| Достижение | Условие |
|---|---|
| Первый шаг | Регистрация |
| Первый расход | Первый расход добавлен |
| Первый доход | Первый доход добавлен |
| Первый друг | Первый друг добавлен |
| Транжира | Единоразовый расход ≥ 10 000 ₽ |
| Любитель ресторанов и кафе | Расходы в категории «Рестораны и кафе» > 30 000 ₽ за текущий месяц |
| Миллионер | Суммарный баланс счетов ≥ 1 000 000 ₽ |
| Сотня тысяч | Суммарный доход ≥ 100 000 ₽ |
| Накопитель | 10 и более доходов |
| Постоянный плательщик | 30 и более расходов |
| Активный пользователь | 5 и более друзей |
| Мастер категорий | 5 и более пользовательских категорий |
| 30 / 60 / 90 дней в строю | Страйк достиг соответствующего значения |
| Неугомонный I / II / III | Страйк сгорал и восстанавливался 5 / 10 / 15 раз |

---

## Страйк

Страйк — количество **уникальных дней**, в которые пользователь добавил хотя бы один расход или доход.

- Увеличивается на 1 при первой операции за день.
- Несколько операций в один день — счётчик не меняется.
- **Grace period:** пропуск до 3 дней не сбрасывает страйк.
- Пропуск **более 3 дней** — страйк сгорает (`streakResetCount++`), отсчёт начинается с 1.

Страйк любого пользователя доступен через `GET /api/users/{userId}/streak`.

---

## Структура проекта

```
src/
├── main/
│   ├── java/ru/annnep/financial/financial/
│   │   ├── config/          # SecurityConfig, OpenApiConfig, GlobalExceptionHandler
│   │   ├── controller/      # REST-контроллеры
│   │   ├── dto/             # Request / Response DTO
│   │   ├── entity/          # JPA-сущности
│   │   ├── repository/      # Spring Data JPA репозитории
│   │   ├── security/        # JwtService, JwtAuthenticationFilter
│   │   └── service/         # Бизнес-логика
│   └── resources/
│       ├── db/changelog/    # Liquibase миграции (SQL)
│       └── application.properties
└── test/
    └── java/                # Интеграционные тесты (Testcontainers)
```

---

## Тесты

Тесты интеграционные — используют реальную PostgreSQL через Testcontainers. **Docker должен быть запущен.**

```bash
./mvnw test
```

| Класс | Тестов |
|---|---|
| `AuthControllerTest` | 8 |
| `AvatarControllerTest` | 14 |
| `AccountControllerTest` | 22 |
| `CategoryControllerTest` | 22 |
| `FriendshipControllerTest` | 21 |
| `ExpenseControllerTest` | 26 |
| `IncomeControllerTest` | 26 |
| `AchievementControllerTest` | 20 |
| `StreakControllerTest` | 20 |
| **Итого** | **180** |

Все тесты зелёные — `BUILD SUCCESS`.
