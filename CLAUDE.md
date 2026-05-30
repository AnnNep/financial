# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Description

REST API for an Android personal finance tracking application. Key features:

- **Accounts** — multiple accounts per user, balance tracking in RUB
- **Transactions** — income and expense entries linked to accounts and categories; paginated with SQL-level filters (date range, amount range, account)
- **Categories** — system-wide and user-defined categories
- **Statistics** — category-level aggregates via SQL GROUP BY (totalAmount + transactionCount); supports filters accountId/dateFrom/dateTo/categoryIds; unified dashboard endpoint `GET /api/statistics/summary`
- **Streak** — consecutive days of financial activity; resets after 3 days of inactivity
- **Achievements** — gamification system; auto-granted by the system or manually by admins
- **Friends** — social connections; view friends' profiles, streaks, and achievements
- **Notifications** — SSE real-time in-app notifications + REST API for notification history; notification settings for Android WorkManager/AlarmManager local push; personalized content endpoint for local push text
- **User management** — admins can block/unblock users via `PUT /api/users/{id}/disable` and `PUT /api/users/{id}/enable`
- **Piggy bank** — savings tracker with a configurable target amount *(planned)*
- **Financial tips** — personalized recommendations *(planned)*

## Running Locally

### Prerequisites

| Requirement | Version |
|---|---|
| Java | 21 |
| Docker | any recent (for PostgreSQL via Testcontainers and local dev) |
| Maven | bundled via `mvnw` wrapper |

> **Windows note:** if `java` on your PATH is not Java 21, prefix every command with the JBR path:
> ```bash
> JAVA_HOME="/c/Program Files/JetBrains/IntelliJIdea2025.2/jbr" ./mvnw <goal>
> ```

### 1. Start PostgreSQL

The app expects PostgreSQL on `localhost:5432`. The quickest way is Docker:

```bash
docker run -d \
  --name financial-db \
  -e POSTGRES_DB=financial \
  -e POSTGRES_USER=financial \
  -e POSTGRES_PASSWORD=financial \
  -p 5432:5432 \
  postgres:16
```

Or set custom credentials via environment variables (see **Configuration** below).

### 2. Run the application

```bash
./mvnw spring-boot:run
```

The app starts on **http://localhost:8080**.
Swagger UI: **http://localhost:8080/swagger-ui.html**

### 3. Run tests

Tests use Testcontainers — Docker must be running. A PostgreSQL container is spun up automatically; no manual DB setup needed.

```bash
./mvnw test
```

### Other useful commands

```bash
./mvnw clean install            # Full build + tests
./mvnw clean compile            # Compile only (no tests)
./mvnw spring-boot:build-image  # Build OCI container image
```

### Configuration

All settings have sensible defaults for local development. Override via environment variables:

| Variable | Default | Description |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/financial` | JDBC connection URL |
| `DB_USER` | `financial` | Database username |
| `DB_PASSWORD` | `financial` | Database password |
| `JWT_SECRET` | *(base64 string)* | Secret key for signing JWT tokens |
| `JWT_EXPIRATION` | `86400000` | Token TTL in milliseconds (24 h) |

Example:
```bash
DB_URL=jdbc:postgresql://myhost:5432/fin \
DB_USER=admin \
DB_PASSWORD=secret \
./mvnw spring-boot:run
```

## Commands (quick reference)

```bash
./mvnw spring-boot:run          # Start the application
./mvnw test                     # Run all tests (requires Docker)
./mvnw clean install            # Full build
./mvnw clean compile            # Compile only
./mvnw spring-boot:build-image  # Build OCI container image
```

## Tech Stack

- **Java 21**, Spring Boot 4.0.4, Maven 3.9.14
- **Database:** PostgreSQL via Spring Data JPA (Hibernate 6), schema managed by Liquibase
- **Security:** Spring Security + stateless JWT (jjwt 0.12.6)
- **API Docs:** SpringDoc OpenAPI 3.0.2 (Swagger UI at `/swagger-ui.html`)
- **Notifications:** SSE (Server-Sent Events) via Spring MVC `SseEmitter` for real-time in-app delivery; REST API for notification history and settings
- **Testing:** JUnit 5 + Testcontainers (PostgreSQL)

## Architecture

Base package: `ru.annnep.financial.financial`

### Layer conventions

| Layer | Location |
|---|---|
| Entities | `entity/` |
| Repositories | `repository/` |
| DTOs | `dto/` |
| Services | `service/` |
| Controllers | `controller/` |
| Security | `security/` |
| Config | `config/` |

### Database migrations

Liquibase SQL migrations in `src/main/resources/db/changelog/sql/`, included via `db.changelog-master.yaml` (`includeAll`).
Name migrations sequentially: `NNN_description.sql`.

| Migration | Description |
|---|---|
| 001 | users table |
| 002 | user_avatars table |
| 003 | contacts table |
| 004 | first_name / last_name columns on users |
| 005 | friendships table |
| 006 | accounts table |
| 007 | categories table + 12 system categories |
| 008 | expenses table |
| 009 | incomes table |
| 010 | achievements table + 12 base achievements |
| 011 | user_achievements table |
| 012 | user_streaks table |
| 013 | 6 streak achievements |
| 014 | color column on categories |
| 015 | transfers table |
| 016 | user_category_overrides table |
| 017 | category type column + 5 system income categories |
| 018 | misc system categories (Разное EXPENSE/INCOME) |
| 019 | test user seed data (see **Test users** below) |
| 020 | notifications table + indexes |
| 021 | notification_settings table |

### Test users

Seeded by migration `019_seed_test_user.sql`. Available in any local environment after running the app.

| username | password | role | description |
|---|---|---|---|
| `testuser` | `Test1234` | USER | Main test account — Иван Петров |
| `alex_friend` | `Friend1234` | USER | Friend of testuser — Алексей Смирнов |
| `maria_friend` | `Friend1234` | USER | Friend of testuser — Мария Иванова |

**testuser pre-loaded data:**
- **3 accounts:** Основной счёт (212 203 ₽), Сберегательный счёт (157 500 ₽), Карта Тинькофф (12 950 ₽)
- **5 custom categories:** Кофейня, Домашние животные, Онлайн-подписки (EXPENSE); Подработка, Кэшбэк (INCOME)
- **13 incomes** (Dec 2025 – Mar 2026): salary, freelance, bonus, cashback, dividends
- **37 expenses** (Jan – Mar 2026): groceries, transport, restaurants, clothing, rent, health, subscriptions, etc.
- **5 transfers** between accounts (monthly savings top-ups + card movements)
- **2 friends:** alex_friend (favourite), maria_friend
- **Streak:** 14 days, 2 resets
- **8 achievements:** Первый шаг, Первый расход, Первый доход, Первый друг, Постоянный плательщик, Накопитель, Любитель ресторанов и кафе, Мастер категорий

To get a JWT for testuser:
```bash
curl -X POST http://localhost:8080/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"testuser","password":"Test1234"}'
```

### Key conventions

- **Ownership isolation** — all user-owned entities use `findByIdAndOwnerId` pattern; foreign resource → 404.
- **System categories** — `system = TRUE`, `owner_id IS NULL`; cannot be modified or deleted by users.
- **Balance changes** — creating an expense decreases account balance; creating an income increases it. Update/delete adjust accordingly. Transfer update fully rolls back the old transfer before applying the new one.
- **Streak** — `StreakService.recordActivity(user)` is called after every expense/income creation. Idempotent per calendar day.
- **Achievement grants** — `AchievementGrantService` is called after expense, income, friendship, category, registration, and streak updates. All grants are idempotent.
- **Admin role** — `Role.ADMIN` maps to `ROLE_ADMIN`. Admin-only endpoints use `@PreAuthorize("hasRole('ADMIN')")` (enabled via `@EnableMethodSecurity` on `SecurityConfig`). Admin endpoints: `PUT /api/users/{id}/disable`, `PUT /api/users/{id}/enable`, achievement management.
- **User blocking** — `UserService.setEnabled(id, boolean)` sets the `enabled` flag on `User`. A disabled user's JWT is still syntactically valid but `UserDetailsService` returns `enabled=false`, causing Spring Security to reject the request with 401.
- **Integration tests** — use `TestcontainersConfiguration` with a real PostgreSQL container. **Never mock the database.**
- **MockMvc setup** — `MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build()` in `@BeforeEach` (Spring Boot 4 removed `@AutoConfigureMockMvc`).
- **JSON dates** — `@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")` on `LocalDateTime` fields in request DTOs; tests use `ObjectMapper` with `JavaTimeModule`.
- **Pagination** — all list endpoints (`GET /api/expenses`, `GET /api/incomes`) return `Page<T>`. Accept `page` (0-based, default 0) and `size` (default 20) query params. Do **not** pass `Sort` to `PageRequest` — ORDER BY is embedded in the repository query.
- **SQL-level transaction filters** — `ExpenseRepository.findPageByOwnerFiltered` and `IncomeRepository.findPageByOwnerFiltered` use **native SQL** with `CAST(:param AS TYPE) IS NULL OR ...` to handle optional null parameters. PostgreSQL type names must be used (`BIGINT`, `TIMESTAMP`, `NUMERIC`), not Hibernate HQL type aliases (`long`, `local_datetime`, `big_decimal`). JPQL `CAST` with these aliases fails Hibernate startup query validation.
- **N+1 prevention** — `@BatchSize(size = 25)` is placed on `Account` and `Category` entity classes. When `findPageByOwnerFiltered` returns a page of entities with lazy `account`/`category` proxies, the first access to any proxy triggers a single batch `SELECT ... WHERE id IN (...)` for up to 25 proxies, reducing a page of 20 from 41 queries to 4.
- **SQL-level categoryIds filter** — `categoryIds` is converted to a CSV string (e.g., `"1,2,3"`) in the service and passed to the native SQL as `:categoryIdsCsv`. The SQL uses `string_to_array(:categoryIdsCsv, ',')::BIGINT[]` with `= ANY(...)` to filter at DB level. This ensures correct `totalElements` counts in paginated responses. An empty/null list → `null` CSV → no filter applied.
- **In-memory filtering** — only `categoryType` is filtered in-memory (stream `.filter(...)`) after the SQL fetch. This is because `categoryType` requires joining the categories table, which is not in `findPageByOwnerFiltered`'s native SQL. In practice expenses always have EXPENSE-type categories and incomes always have INCOME-type categories (enforced at creation), so this filter is rarely needed.
- **Statistics aggregation** — `StatisticsService` uses `ExpenseRepository.findCategorySummary` / `IncomeRepository.findCategorySummary` — single native SQL `GROUP BY c.id` queries. Results are mapped via `CategorySummaryProjection` interface (Spring Data native-query projection; column aliases are case-insensitive). `UserCategoryOverride` name/color is applied in the service layer after the DB query. `findAllByOwner` is no longer used for statistics.
- **Transfer update** — `PUT /api/transfers/{id}` rolls back the old transfer (restores balances) then applies the new one atomically in a single `@Transactional` method. Validates sufficient funds on the new source account after rollback.
- **User entity** — uses `@Getter/@Setter/@EqualsAndHashCode(of="id")/@ToString(exclude="password")` instead of `@Data` to avoid JPA proxy issues (Hibernate lazy-loading breaks with `@Data` equals/hashCode based on all fields).
- **Notifications** — `NotificationService.createNotification(user, type, title, body, payload)` persists a notification and pushes it via SSE. Checks `NotificationSettings` before creating — if the user disabled a notification type, it is not created. SSE push is fire-and-forget; failures are logged but never propagate.
- **SSE emitters** — `SseEmitterService` manages a `ConcurrentHashMap<Long, SseEmitter>`. 30-min timeout per emitter. One emitter per user; reconnection replaces the old one. Cleanup via `onCompletion`/`onTimeout`/`onError` callbacks.
- **Notification settings** — `NotificationSettingsService.getSettings()` lazy-creates default settings on first access. `enabled` and `reminderTime` are consumed by the Android client for WorkManager scheduling. `achievementNotifications`, `friendNotifications`, `streakReminders` control server-side notification creation.
- **Notification content** — `NotificationContentService.getContent(user)` returns personalized text based on the user's current streak. Used by Android WorkManager to display local push notifications.

### Error mapping (`GlobalExceptionHandler`)

| Exception | HTTP status |
|---|---|
| `IllegalArgumentException` | 400 Bad Request |
| `BadCredentialsException` | 401 Unauthorized |
| `NoSuchElementException` | 404 Not Found |
| `IllegalStateException` | 409 Conflict |
