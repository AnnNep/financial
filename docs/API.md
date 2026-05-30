# Financial App — API Reference

**Base URL:** `http://<host>:8080`
**Auth:** Bearer JWT — передаётся заголовком `Authorization: Bearer <token>` на всех защищённых эндпоинтах.
**Swagger UI:** `http://localhost:8080/swagger-ui.html`
**Дата актуальности:** 2026-03-28

---

## Содержание

1. [Аутентификация](#1-аутентификация)
2. [Счета](#2-счета)
3. [Категории](#3-категории)
4. [Расходы](#4-расходы)
5. [Доходы](#5-доходы)
6. [Переводы между счетами](#6-переводы-между-счетами)
7. [Статистика и дашборд](#7-статистика-и-дашборд)
8. [Профиль и аватар](#8-профиль-и-аватар)
9. [Достижения](#9-достижения)
10. [Стрик](#10-стрик)
11. [Друзья и контакты](#11-друзья-и-контакты)
12. [Уведомления](#12-уведомления)
13. [Настройки уведомлений](#13-настройки-уведомлений)
14. [Контент для локальных уведомлений](#14-контент-для-локальных-уведомлений)
15. [Управление пользователями (Admin)](#15-управление-пользователями-admin)
16. [Форматы данных](#16-форматы-данных)
17. [Коды ошибок](#17-коды-ошибок)
18. [Сценарии дашборда (пошаговые примеры)](#18-сценарии-дашборда)
19. [Сценарии уведомлений (пошаговые примеры)](#19-сценарии-уведомлений)

---

## 1. Аутентификация

### Регистрация

```
POST /auth/register
```

**Тело:**
```json
{
  "username": "ivan",
  "email": "ivan@example.com",
  "password": "secret123"
}
```

**Ответ `200`:**
```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9..."
}
```

---

### Вход

```
POST /auth/login
```

**Тело:**
```json
{
  "username": "ivan",
  "password": "secret123"
}
```

**Ответ `200`:**
```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9..."
}
```

> Токен действует 24 часа. Заблокированный пользователь получает `401` даже с валидным токеном.

---

## 2. Счета

### Список счетов

```
GET /api/accounts
```

**Ответ `200`:**
```json
[
  {
    "id": 1,
    "name": "Дебетовая карта",
    "balance": 15000.00,
    "createdAt": "2024-01-10T12:00:00"
  }
]
```

---

### Получить счёт

```
GET /api/accounts/{id}
```

---

### Создать счёт

```
POST /api/accounts
```

**Тело:**
```json
{
  "name": "Наличные",
  "balance": 5000.00
}
```

**Ответ `201`:** объект счёта.

---

### Обновить счёт

```
PUT /api/accounts/{id}
```

**Тело:** то же, что при создании.

---

### Удалить счёт

```
DELETE /api/accounts/{id}
```

**Ответ `204`.** Удаление невозможно, если на счёте есть транзакции → `409`.

---

## 3. Категории

Категории бывают **системные** (`system: true`, `ownerId: null`) и **пользовательские**.
Системные нельзя удалять. Обновление системной категории создаёт **персональный override** (имя/цвет).

### Список доступных категорий

```
GET /api/categories
```

Возвращает системные + пользовательские категории текущего пользователя.

**Ответ `200`:**
```json
[
  {
    "id": 1,
    "name": "Продукты питания",
    "type": "EXPENSE",
    "color": "#4CAF50",
    "system": true,
    "ownerId": null
  },
  {
    "id": 42,
    "name": "Фриланс",
    "type": "INCOME",
    "color": "#2196F3",
    "system": false,
    "ownerId": 7
  }
]
```

**Фильтр по типу:**
```
GET /api/categories?type=EXPENSE
GET /api/categories?type=INCOME
```

---

### Создать категорию

```
POST /api/categories
```

**Тело:**
```json
{
  "name": "Спорт",
  "type": "EXPENSE",
  "color": "#FF5722"
}
```

`color` опционален — по умолчанию генерируется автоматически. Формат `#RRGGBB`.

**Ответ `201`.**

---

### Обновить категорию

```
PUT /api/categories/{id}
```

Для системных — сохраняет персональный override (имя/цвет). Тип менять нельзя.

---

### Удалить категорию

```
DELETE /api/categories/{id}
```

Только пользовательские. Транзакции по категории удаляются, балансы счетов восстанавливаются.

---

## 4. Расходы

### Схема объекта `ExpenseResponse`

```json
{
  "id": 101,
  "accountId": 1,
  "accountName": "Дебетовая карта",
  "categoryId": 3,
  "categoryName": "Продукты питания",
  "categorySystem": true,
  "categoryType": "EXPENSE",
  "categoryColor": "#4CAF50",
  "amount": 350.50,
  "comment": "Магазин",
  "date": "2024-06-15T14:30:00",
  "createdAt": "2024-06-15T14:31:05"
}
```

### Список расходов с фильтрами

```
GET /api/expenses
```

**Query-параметры** (все опциональны, комбинируются через AND):

| Параметр | Тип | Описание |
|---|---|---|
| `accountId` | Long | Фильтр по счёту |
| `categoryId` | Long | Фильтр по одной категории |
| `categoryIds` | Long[] | Фильтр по нескольким категориям (повторяется: `?categoryIds=1&categoryIds=2`) |
| `categoryType` | String | `EXPENSE` или `INCOME` |
| `date` | yyyy-MM-dd | Конкретная дата (перекрывает dateFrom/dateTo) |
| `dateFrom` | yyyy-MM-dd | Начало диапазона (включительно) |
| `dateTo` | yyyy-MM-dd | Конец диапазона (включительно) |
| `amountFrom` | Decimal | Минимальная сумма |
| `amountTo` | Decimal | Максимальная сумма |
| `page` | int | Номер страницы, 0-based (по умолчанию: 0) |
| `size` | int | Размер страницы (по умолчанию: 20) |

**Ответ `200` — Page:**
```json
{
  "content": [ /* массив ExpenseResponse */ ],
  "totalElements": 57,
  "totalPages": 3,
  "number": 0,
  "size": 20,
  "first": true,
  "last": false,
  "empty": false
}
```

**Примеры:**
```
GET /api/expenses?accountId=1&dateFrom=2024-06-01&dateTo=2024-06-30
GET /api/expenses?categoryIds=3&categoryIds=5&amountFrom=100
GET /api/expenses?page=1&size=10
```

---

### Расходы по категории (детальный экран)

```
GET /api/expenses/by-category/{categoryId}
```

Используется при переходе с карточки категории на дашборде.

**Query-параметры:**

| Параметр | Описание |
|---|---|
| `accountId` | Только транзакции по конкретному счёту |
| `amountFrom` | Минимальная сумма |
| `amountTo` | Максимальная сумма |
| `dateFrom` | Начало диапазона (yyyy-MM-dd) |
| `dateTo` | Конец диапазона (yyyy-MM-dd) |
| `page` | Номер страницы (default 0) |
| `size` | Размер страницы (default 20) |

**Ответ `200`:** то же `Page<ExpenseResponse>`, что и в GET /api/expenses.

`totalElements` и `totalPages` всегда корректны — фильтрация выполняется на уровне SQL.

**Примеры:**
```
# Все расходы по категории "Продукты"
GET /api/expenses/by-category/3

# Расходы по категории, только с дебетовой карты
GET /api/expenses/by-category/3?accountId=1

# С дополнительными фильтрами
GET /api/expenses/by-category/3?accountId=1&dateFrom=2024-06-01&amountFrom=500&page=0&size=20
```

---

### Фильтрация через POST (тело запроса)

```
POST /api/expenses/filter
```

**Тело:**
```json
{
  "accountId": 1,
  "categoryIds": [3, 5],
  "dateFrom": "2024-06-01",
  "dateTo": "2024-06-30",
  "amountFrom": 100,
  "amountTo": 5000
}
```

Все поля опциональны. Ответ — `Page<ExpenseResponse>`.

---

### Получить расход по ID

```
GET /api/expenses/{id}
```

Ответ `200` — `ExpenseResponse` или `404` если не найден / чужой.

---

### Создать расход

```
POST /api/expenses
```

**Тело:**
```json
{
  "accountId": 1,
  "categoryId": 3,
  "amount": 350.50,
  "comment": "Магазин",
  "date": "2024-06-15T14:30:00"
}
```

`comment` и `date` опциональны. При создании баланс счёта **уменьшается** на `amount`.

**Ответ `201`:** `ExpenseResponse`.

---

### Обновить расход

```
PUT /api/expenses/{id}
```

Тело то же, что при создании. Баланс счётов пересчитывается автоматически (в том числе при смене счёта).

---

### Удалить расход

```
DELETE /api/expenses/{id}
```

**Ответ `204`.** Баланс счёта **увеличивается** на сумму расхода.

---

## 5. Доходы

Полная симметрия с расходами. Базовый путь `/api/incomes`.

| Расходы | Доходы | Отличие |
|---|---|---|
| `POST /api/expenses` | `POST /api/incomes` | Баланс **увеличивается** при создании |
| `GET /api/expenses` | `GET /api/incomes` | Те же фильтры |
| `GET /api/expenses/by-category/{id}` | `GET /api/incomes/by-category/{id}` | Те же параметры |
| `DELETE /api/expenses/{id}` | `DELETE /api/incomes/{id}` | Баланс **уменьшается** при удалении |

**Схема `IncomeResponse`** идентична `ExpenseResponse` (поле `categoryType` всегда `"INCOME"`).

---

## 6. Переводы между счетами

### Список переводов

```
GET /api/transfers
```

**Ответ `200`:** `List<TransferResponse>`

```json
[
  {
    "id": 5,
    "fromAccountId": 1,
    "fromAccountName": "Дебетовая карта",
    "toAccountId": 2,
    "toAccountName": "Копилка",
    "amount": 10000.00,
    "comment": "Отложить на отпуск",
    "date": "2024-06-20T10:00:00"
  }
]
```

---

### Создать перевод

```
POST /api/transfers
```

**Тело:**
```json
{
  "fromAccountId": 1,
  "toAccountId": 2,
  "amount": 5000.00,
  "comment": "Пополнение копилки",
  "date": "2024-06-20T10:00:00"
}
```

`comment` и `date` опциональны. `fromAccountId ≠ toAccountId`. Баланс `fromAccount` уменьшается, `toAccount` увеличивается.

**Ответ `201`:** `TransferResponse`.
**`400`:** недостаточно средств или одинаковые счета.

---

### Обновить перевод

```
PUT /api/transfers/{id}
```

Тело то же, что при создании. Старый перевод полностью откатывается, применяется новый.

---

### Удалить перевод

```
DELETE /api/transfers/{id}
```

**Ответ `204`.** Балансы восстанавливаются.

---

## 7. Статистика и дашборд

Все три эндпоинта предназначены для дашборда. Они возвращают агрегированные данные (SQL `GROUP BY`), а не списки транзакций — масштабируются на любое количество записей.

### Схема `CategorySummaryResponse`

```json
{
  "categoryId": 3,
  "categoryName": "Продукты питания",
  "categoryColor": "#4CAF50",
  "categoryType": "EXPENSE",
  "totalAmount": 12500.00,
  "transactionCount": 23
}
```

| Поле | Описание |
|---|---|
| `categoryId` | ID категории |
| `categoryName` | Название (с учётом персонального override) |
| `categoryColor` | Цвет (`#RRGGBB`, с учётом персонального override) |
| `categoryType` | `EXPENSE` или `INCOME` |
| `totalAmount` | Сумма всех транзакций по категории в рамках фильтра |
| `transactionCount` | Количество транзакций |

Список отсортирован по `totalAmount` DESC.

---

### Расходы по категориям

```
GET /api/statistics/expenses/by-category
```

**Query-параметры:**

| Параметр | Тип | Описание |
|---|---|---|
| `accountId` | Long | Фильтр по счёту; отсутствует = все счета (режим «копилка») |
| `categoryIds` | Long[] | Фильтр по категориям (`?categoryIds=1&categoryIds=2`) |
| `dateFrom` | yyyy-MM-dd | Начало периода (включительно) |
| `dateTo` | yyyy-MM-dd | Конец периода (включительно) |

**Ответ `200`:** `List<CategorySummaryResponse>` (пустой список если нет расходов).

**Примеры:**
```
# Все расходы за июнь по всем счетам
GET /api/statistics/expenses/by-category?dateFrom=2024-06-01&dateTo=2024-06-30

# Расходы только с дебетовой карты за текущий месяц
GET /api/statistics/expenses/by-category?accountId=1&dateFrom=2024-06-01&dateTo=2024-06-30

# Статистика по конкретным категориям
GET /api/statistics/expenses/by-category?categoryIds=3&categoryIds=5&dateFrom=2024-06-01
```

---

### Доходы по категориям

```
GET /api/statistics/incomes/by-category
```

Те же параметры. Ответ — `List<CategorySummaryResponse>` с `categoryType: "INCOME"`.

---

### Сводная статистика (расходы + доходы за один запрос)

```
GET /api/statistics/summary
```

Возвращает оба списка одним запросом. Удобен для первичной загрузки дашборда.

**Query-параметры:** `accountId`, `dateFrom`, `dateTo` (применяются к обоим спискам).

**Ответ `200`:**
```json
{
  "expenses": [
    {
      "categoryId": 3,
      "categoryName": "Продукты питания",
      "categoryColor": "#4CAF50",
      "categoryType": "EXPENSE",
      "totalAmount": 12500.00,
      "transactionCount": 23
    }
  ],
  "incomes": [
    {
      "categoryId": 12,
      "categoryName": "Зарплата",
      "categoryColor": "#2196F3",
      "categoryType": "INCOME",
      "totalAmount": 85000.00,
      "transactionCount": 1
    }
  ]
}
```

**Примеры:**
```
# Дашборд за текущий месяц по всем счетам (режим «копилка»)
GET /api/statistics/summary?dateFrom=2024-06-01&dateTo=2024-06-30

# Дашборд по конкретному счёту
GET /api/statistics/summary?accountId=1&dateFrom=2024-06-01&dateTo=2024-06-30
```

---

## 8. Профиль и аватар

### Профиль текущего пользователя

```
GET /api/users/me
```

**Ответ `200`:**
```json
{
  "id": 7,
  "username": "ivan",
  "email": "ivan@example.com",
  "firstName": "Иван",
  "lastName": "Петров",
  "avatarUrl": "/api/avatars/7"
}
```

---

### Обновить профиль

```
PUT /api/users/me
```

**Тело:**
```json
{
  "firstName": "Иван",
  "lastName": "Петров"
}
```

---

### Загрузить аватар

```
POST /api/avatars
Content-Type: multipart/form-data
```

**Поле:** `file` (изображение). **Ответ `200`**.

---

### Получить аватар

```
GET /api/avatars/{userId}
```

Возвращает изображение (`image/*`). `404` если аватара нет.

---

## 9. Достижения

### Список достижений пользователя

```
GET /api/achievements/my
```

**Ответ `200`:** `List<UserAchievementResponse>`

```json
[
  {
    "achievementId": 1,
    "name": "Первый расход",
    "description": "Создай свой первый расход",
    "iconUrl": null,
    "grantedAt": "2024-06-01T10:00:00"
  }
]
```

---

### Список всех достижений (справочник)

```
GET /api/achievements
```

---

### Выдать достижение пользователю (Admin)

```
POST /api/achievements/{achievementId}/grant/{userId}
```

**Ответ `200`.**

---

## 10. Стрик

Стрик — количество consecutive дней финансовой активности. Сбрасывается через 3 дня без транзакций.

```
GET /api/streaks/my
```

**Ответ `200`:**
```json
{
  "currentStreak": 5,
  "longestStreak": 14,
  "lastActivityDate": "2024-06-15"
}
```

---

## 11. Друзья и контакты

### Отправить запрос в друзья

```
POST /api/friendships/request
```

**Тело:**
```json
{ "username": "anna" }
```

---

### Принять / отклонить запрос

```
PUT /api/friendships/{id}/accept
PUT /api/friendships/{id}/decline
```

---

### Список друзей

```
GET /api/friendships
```

**Ответ:** `List<FriendResponse>` с полями `userId`, `username`, `streak`, `achievementCount`.

---

### Профиль друга

```
GET /api/friendships/{userId}/profile
```

Возвращает публичный профиль: аватар, стрик, достижения.

---

### Контакты (приглашения из телефонной книги)

```
GET /api/contacts           # список контактов из телефонной книги
POST /api/contacts          # добавить контакт по телефону
DELETE /api/contacts/{id}   # удалить контакт
```

---

## 12. Уведомления

Система уведомлений состоит из трёх компонентов:

1. **SSE (Server-Sent Events)** — real-time доставка уведомлений, пока пользователь в приложении
2. **REST API** — получение истории уведомлений, управление статусом прочтения
3. **Настройки + контент** — для Android WorkManager/AlarmManager локальных push-уведомлений

### Типы уведомлений

| Тип | Когда создаётся | Пример |
|---|---|---|
| `ACHIEVEMENT` | Пользователь получает новое достижение | «Вы получили: Первый расход» |
| `FRIEND_REQUEST` | Другой пользователь добавил вас в друзья | «Иван Test добавил(а) вас в друзья» |
| `STREAK_MILESTONE` | Streak достиг milestone (7, 14, 30, 60, 90 дней) | «Поздравляем! Вы ведёте финансы 30 дней подряд!» |

Уведомления создаются **автоматически** сервером при соответствующих событиях. Ручное создание уведомлений через API не предусмотрено.

---

### Объект Notification

```json
{
  "id": 42,
  "type": "ACHIEVEMENT",
  "title": "Новое достижение!",
  "body": "Вы получили: Первый расход",
  "payload": "{\"achievementId\": 5}",
  "read": false,
  "createdAt": "2026-04-11T14:30:00"
}
```

| Поле | Тип | Описание |
|---|---|---|
| `id` | `long` | Уникальный идентификатор уведомления |
| `type` | `string` | Тип: `ACHIEVEMENT`, `FRIEND_REQUEST`, `STREAK_MILESTONE` |
| `title` | `string` | Заголовок уведомления |
| `body` | `string` | Текст уведомления |
| `payload` | `string` (JSON) | Дополнительные данные (nullable). Содержимое зависит от типа |
| `read` | `boolean` | Прочитано ли уведомление |
| `createdAt` | `datetime` | Дата и время создания |

**Payload по типам:**

| Тип | Payload | Пример |
|---|---|---|
| `ACHIEVEMENT` | `achievementId` | `{"achievementId": 5}` |
| `FRIEND_REQUEST` | `friendId` — ID пользователя, который добавил вас | `{"friendId": 12}` |
| `STREAK_MILESTONE` | `streakDays` — количество дней streak | `{"streakDays": 30}` |

---

### SSE-поток уведомлений (real-time)

```
GET /api/notifications/stream
Accept: text/event-stream
Authorization: Bearer <token>
```

Открывает постоянное SSE-соединение. Сервер отправляет события при создании новых уведомлений.

**Формат события:**
```
event: notification
data: {"id":42,"type":"ACHIEVEMENT","title":"Новое достижение!","body":"Вы получили: Первый расход","payload":"{\"achievementId\":5}","read":false,"createdAt":"2026-04-11T14:30:00"}
```

**Характеристики:**
- Таймаут соединения: **30 минут**. После таймаута клиент должен переподключиться.
- При переподключении создаётся новый emitter, старый завершается.
- Одно активное соединение на пользователя. Повторное подключение заменяет предыдущее.
- Если клиент отключён — уведомление всё равно сохраняется в БД и доступно через `GET /api/notifications`.

**Пример Android-клиента (OkHttp SSE):**
```kotlin
val request = Request.Builder()
    .url("http://host:8080/api/notifications/stream")
    .header("Authorization", "Bearer $token")
    .header("Accept", "text/event-stream")
    .build()

val sse = OkHttpClient().newCall(request).execute()
// Читать поток событий и отображать in-app уведомления
```

**Ответ:** `200` с `Content-Type: text/event-stream`.

**Ошибки:**

| Код | Причина |
|---|---|
| `401` | Отсутствует или невалидный JWT |

---

### Список уведомлений

```
GET /api/notifications
Authorization: Bearer <token>
```

Возвращает уведомления текущего пользователя с пагинацией, отсортированные по дате (новые первыми).

**Query-параметры:**

| Параметр | Тип | Обязательный | По умолчанию | Описание |
|---|---|---|---|---|
| `since` | `datetime` (ISO) | нет | — | Только уведомления после указанной даты |
| `page` | `int` | нет | `0` | Номер страницы (0-based) |
| `size` | `int` | нет | `20` | Размер страницы |

**Пример с фильтром:**
```
GET /api/notifications?since=2026-04-10T00:00:00&page=0&size=10
```

**Ответ `200`:**
```json
{
  "content": [
    {
      "id": 42,
      "type": "ACHIEVEMENT",
      "title": "Новое достижение!",
      "body": "Вы получили: Первый расход",
      "payload": "{\"achievementId\": 5}",
      "read": false,
      "createdAt": "2026-04-11T14:30:00"
    }
  ],
  "totalElements": 15,
  "totalPages": 2,
  "number": 0,
  "size": 10
}
```

---

### Количество непрочитанных

```
GET /api/notifications/unread-count
Authorization: Bearer <token>
```

Используется для отображения бейджа (badge) на иконке уведомлений в приложении.

**Ответ `200`:**
```json
{
  "count": 3
}
```

---

### Пометить как прочитанное

```
PUT /api/notifications/{id}/read
Authorization: Bearer <token>
```

**Ответ `204`.** Тело ответа отсутствует.

**Ошибки:**

| Код | Причина |
|---|---|
| `404` | Уведомление не найдено или принадлежит другому пользователю |

---

### Пометить все как прочитанные

```
PUT /api/notifications/read-all
Authorization: Bearer <token>
```

Помечает **все** непрочитанные уведомления текущего пользователя как прочитанные.

**Ответ `204`.** Тело ответа отсутствует.

---

## 13. Настройки уведомлений

Настройки определяют, какие типы уведомлений создаются на сервере и какие параметры использует Android-клиент для планирования локальных push-уведомлений через WorkManager/AlarmManager.

### Объект NotificationSettings

```json
{
  "enabled": true,
  "reminderTime": "20:00:00",
  "streakReminders": true,
  "achievementNotifications": true,
  "friendNotifications": true
}
```

| Поле | Тип | По умолчанию | Описание |
|---|---|---|---|
| `enabled` | `boolean` | `true` | Включены ли локальные push-уведомления (WorkManager) |
| `reminderTime` | `time` (HH:mm:ss) | `20:00:00` | Время ежедневного напоминания (локальное время пользователя) |
| `streakReminders` | `boolean` | `true` | Отправлять уведомления при достижении milestone streak |
| `achievementNotifications` | `boolean` | `true` | Создавать уведомления при получении достижений |
| `friendNotifications` | `boolean` | `true` | Создавать уведомления при добавлении в друзья |

> **Важно:** `achievementNotifications`, `friendNotifications` и `streakReminders` влияют на серверную логику — если выключено, уведомление соответствующего типа **не создаётся** в БД и не отправляется по SSE. Поле `enabled` и `reminderTime` используются только Android-клиентом для настройки WorkManager.

---

### Получить настройки

```
GET /api/notification-settings
Authorization: Bearer <token>
```

Возвращает текущие настройки. Если настройки ещё не были сохранены, возвращаются значения по умолчанию (и автоматически создаётся запись в БД).

**Ответ `200`:**
```json
{
  "enabled": true,
  "reminderTime": "20:00:00",
  "streakReminders": true,
  "achievementNotifications": true,
  "friendNotifications": true
}
```

---

### Обновить настройки

```
PUT /api/notification-settings
Authorization: Bearer <token>
Content-Type: application/json
```

**Тело:**
```json
{
  "enabled": false,
  "reminderTime": "09:30:00",
  "streakReminders": true,
  "achievementNotifications": true,
  "friendNotifications": false
}
```

Все поля обязательны.

**Ответ `200`:** Возвращает обновлённые настройки (тот же формат, что и GET).

---

## 14. Контент для локальных уведомлений

Эндпоинт для Android WorkManager/AlarmManager. Возвращает персонализированный текст для локального push-уведомления, основанный на текущем состоянии streak пользователя.

### Получить контент

```
GET /api/notification-content
Authorization: Bearer <token>
```

**Ответ `200`:**
```json
{
  "title": "Ваш страйк: 14 дней!",
  "body": "Не забудьте записать расходы, чтобы не потерять страйк!"
}
```

**Варианты ответа:**

| Состояние streak | title | body |
|---|---|---|
| Активный (> 0 дней) | «Ваш страйк: N дней!» | «Не забудьте записать расходы, чтобы не потерять страйк!» |
| Нет streak (= 0) | «Финансовый трекер» | «Начните новый страйк — запишите расходы за сегодня!» |
| Нет записи о streak | «Финансовый трекер» | «Не забудьте записать свои расходы за сегодня!» |

> Плюрализация дней: 1 день, 2 дня, 5 дней, 11 дней, 21 день, 22 дня и т.д.

---

## 15. Управление пользователями (Admin)

Требует роль `ROLE_ADMIN`. Обычный пользователь получает `403`.

### Заблокировать пользователя

```
PUT /api/users/{id}/disable
```

**Ответ `204`.** Все текущие JWT пользователя немедленно перестают работать (статус `enabled=false` проверяется при каждом запросе).

---

### Разблокировать пользователя

```
PUT /api/users/{id}/enable
```

**Ответ `204`.**

---

## 16. Форматы данных

### Дата и время

| Тип | Формат | Пример |
|---|---|---|
| `LocalDateTime` (тело запроса) | `yyyy-MM-dd'T'HH:mm:ss` | `"2024-06-15T14:30:00"` |
| `LocalDate` (query-параметр) | `yyyy-MM-dd` | `2024-06-15` |
| `LocalDateTime` (ответ) | ISO-8601 | `"2024-06-15T14:30:00"` |

### Суммы

Все суммы — `decimal` с 2 знаками после запятой. Не используйте `float/double` на клиенте — риск потери точности.

### Пагинация

Все листинги транзакций возвращают объект `Page<T>`:

```json
{
  "content": [ /* элементы текущей страницы */ ],
  "totalElements": 57,
  "totalPages": 3,
  "number": 0,        // номер текущей страницы (0-based)
  "size": 20,
  "first": true,
  "last": false,
  "empty": false,
  "numberOfElements": 20  // количество элементов на текущей странице
}
```

**Важно:** `totalElements` и `totalPages` корректны даже при использовании фильтров — фильтрация происходит на уровне SQL.

---

## 17. Коды ошибок

| HTTP | Причина |
|---|---|
| `400 Bad Request` | Ошибка валидации: отсутствует обязательное поле, неверный формат, недостаточно средств |
| `401 Unauthorized` | Отсутствует или истёк JWT; пользователь заблокирован |
| `403 Forbidden` | Требуется роль ADMIN |
| `404 Not Found` | Ресурс не найден или принадлежит другому пользователю |
| `409 Conflict` | Конфликт состояния (например, удаление счёта с транзакциями) |

**Формат тела ошибки:**
```json
{
  "message": "Insufficient funds: account balance is 500.00"
}
```

---

## 18. Сценарии дашборда

### Сценарий A: Загрузка дашборда (все счета, текущий месяц)

```
GET /api/statistics/summary?dateFrom=2024-06-01&dateTo=2024-06-30
```

Один запрос — получаем карточки расходов и доходов по категориям.

---

### Сценарий B: Дашборд с выбранным счётом

```
GET /api/statistics/summary?accountId=1&dateFrom=2024-06-01&dateTo=2024-06-30
```

---

### Сценарий C: Фильтрация по категориям на дашборде (вкладка РАСХОДЫ)

```
GET /api/statistics/expenses/by-category?accountId=1&categoryIds=3&categoryIds=5&dateFrom=2024-06-01&dateTo=2024-06-30
```

---

### Сценарий D: Переход на детальный экран категории

Пользователь нажал на карточку «Продукты питания» (categoryId=3) при выбранном счёте (accountId=1):

```
GET /api/expenses/by-category/3?accountId=1&dateFrom=2024-06-01&dateTo=2024-06-30&page=0&size=20
```

Ответ — список транзакций с правильными `totalElements` и `totalPages`.

Пролистывание:
```
GET /api/expenses/by-category/3?accountId=1&dateFrom=2024-06-01&dateTo=2024-06-30&page=1&size=20
```

---

### Сценарий E: Режим «копилка» (accountId не выбран)

```
# Карточки по всем счетам
GET /api/statistics/summary?dateFrom=2024-06-01&dateTo=2024-06-30

# Переход на категорию в режиме копилки
GET /api/expenses/by-category/3?dateFrom=2024-06-01&dateTo=2024-06-30&page=0&size=20
```

---

### Сценарий F: Дополнительная фильтрация на детальном экране (сумма)

```
GET /api/expenses/by-category/3?accountId=1&amountFrom=500&amountTo=5000&page=0&size=20
```

---

### Сценарий G: Создание расхода

```
POST /api/expenses
{
  "accountId": 1,
  "categoryId": 3,
  "amount": 350.50,
  "comment": "Пятёрочка"
}
```

После создания обновить статистику:
```
GET /api/statistics/summary?accountId=1&dateFrom=2024-06-01&dateTo=2024-06-30
```

---

### Сценарий H: Перевод между счетами

```
POST /api/transfers
{
  "fromAccountId": 1,
  "toAccountId": 2,
  "amount": 10000.00,
  "comment": "Пополнение копилки"
}
```

После перевода получить обновлённые балансы:
```
GET /api/accounts
```

---

## Быстрый справочник эндпоинтов дашборда

| Экран | Эндпоинт | Параметры |
|---|---|---|
| Загрузка дашборда | `GET /api/statistics/summary` | `accountId?`, `dateFrom?`, `dateTo?` |
| Карточки расходов с фильтром по категориям | `GET /api/statistics/expenses/by-category` | `accountId?`, `categoryIds?`, `dateFrom?`, `dateTo?` |
| Карточки доходов с фильтром по категориям | `GET /api/statistics/incomes/by-category` | `accountId?`, `categoryIds?`, `dateFrom?`, `dateTo?` |
| Детальный экран расходов по категории | `GET /api/expenses/by-category/{id}` | `accountId?`, `amountFrom?`, `amountTo?`, `dateFrom?`, `dateTo?`, `page`, `size` |
| Детальный экран доходов по категории | `GET /api/incomes/by-category/{id}` | `accountId?`, `amountFrom?`, `amountTo?`, `dateFrom?`, `dateTo?`, `page`, `size` |
| Все расходы (полный список) | `GET /api/expenses` | все фильтры + `page`, `size` |
| Все доходы (полный список) | `GET /api/incomes` | все фильтры + `page`, `size` |

---

## 19. Сценарии уведомлений

### Сценарий A: Инициализация уведомлений при запуске приложения

Android-клиент при запуске выполняет три параллельных запроса:

```
GET /api/notification-settings        → настройки для WorkManager
GET /api/notifications/unread-count   → число для бейджа
GET /api/notifications?page=0&size=20 → последние уведомления для экрана
```

На основе `notification-settings`:
- Если `enabled = true` — запланировать WorkManager periodic task на `reminderTime`
- Если `enabled = false` — отменить запланированные задачи

---

### Сценарий B: Подключение SSE при открытии приложения

При переходе на главный экран приложения:

```
GET /api/notifications/stream
Accept: text/event-stream
Authorization: Bearer <token>
```

Клиент слушает SSE-поток. При получении события `notification`:
1. Показать in-app баннер / snackbar с `title` и `body`
2. Инкрементировать счётчик бейджа
3. Добавить уведомление в локальный список

При переходе приложения в background — закрыть SSE-соединение.
При возврате в foreground — переподключиться к SSE.

---

### Сценарий C: Экран уведомлений (лента)

Пользователь открывает экран уведомлений:

```
GET /api/notifications?page=0&size=20
```

Скролл вниз (подгрузка):
```
GET /api/notifications?page=1&size=20
```

Пользователь нажимает на уведомление → пометить как прочитанное:
```
PUT /api/notifications/{id}/read
```

Кнопка «Прочитать все»:
```
PUT /api/notifications/read-all
```

После `read-all` обновить бейдж:
```
GET /api/notifications/unread-count
```

---

### Сценарий D: Навигация из уведомления

При нажатии на уведомление клиент использует `type` и `payload` для навигации:

| type | payload | Куда перейти |
|---|---|---|
| `ACHIEVEMENT` | `{"achievementId": 5}` | Экран достижений |
| `FRIEND_REQUEST` | `{"friendId": 12}` | Профиль пользователя с id=12 |
| `STREAK_MILESTONE` | `{"streakDays": 30}` | Экран streak |

---

### Сценарий E: WorkManager — ежедневное напоминание

WorkManager periodic task выполняется в `reminderTime` (например, 20:00):

```
GET /api/notification-content
Authorization: Bearer <token>
```

Ответ:
```json
{
  "title": "Ваш страйк: 14 дней!",
  "body": "Не забудьте записать расходы, чтобы не потерять страйк!"
}
```

Клиент показывает системное (локальное) уведомление с полученными `title` и `body`.

> Этот эндпоинт **не использует FCM**. Уведомление создаётся и показывается полностью на стороне Android. Сервер только предоставляет персонализированный текст.

---

### Сценарий F: Изменение настроек уведомлений

Пользователь на экране настроек переключает тумблеры:

```
PUT /api/notification-settings
{
  "enabled": true,
  "reminderTime": "09:00:00",
  "streakReminders": true,
  "achievementNotifications": false,
  "friendNotifications": true
}
```

После успешного ответа `200`:
1. Перепланировать WorkManager на новое `reminderTime` (09:00)
2. `achievementNotifications = false` — сервер перестанет создавать уведомления типа `ACHIEVEMENT` (и по SSE они приходить не будут)

---

### Сценарий G: Обработка обрыва SSE-соединения

Если SSE-соединение оборвалось (таймаут 30 мин, потеря сети, переход в background):

1. При возврате в foreground — переподключиться к SSE
2. Запросить пропущенные уведомления:
   ```
   GET /api/notifications?since=<timestamp последнего полученного уведомления>
   ```
3. Обновить бейдж:
   ```
   GET /api/notifications/unread-count
   ```

---

## Быстрый справочник эндпоинтов уведомлений

| Назначение | Эндпоинт | Метод | Auth |
|---|---|---|---|
| SSE-поток (real-time) | `/api/notifications/stream` | GET | JWT |
| Список уведомлений | `/api/notifications` | GET | JWT |
| Непрочитанные (бейдж) | `/api/notifications/unread-count` | GET | JWT |
| Пометить прочитанным | `/api/notifications/{id}/read` | PUT | JWT |
| Прочитать все | `/api/notifications/read-all` | PUT | JWT |
| Получить настройки | `/api/notification-settings` | GET | JWT |
| Обновить настройки | `/api/notification-settings` | PUT | JWT |
| Контент для local push | `/api/notification-content` | GET | JWT |
