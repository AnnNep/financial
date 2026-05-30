package ru.annnep.financial.financial;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import ru.annnep.financial.financial.dto.AccountRequest;
import ru.annnep.financial.financial.dto.CategoryRequest;
import ru.annnep.financial.financial.dto.ExpenseRequest;
import ru.annnep.financial.financial.dto.IncomeRequest;
import ru.annnep.financial.financial.dto.LoginRequest;
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.dto.TransactionFilterRequest;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.repository.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Единый сквозной E2E-тест полного пользовательского сценария.
 *
 * Сценарий:
 *  1.  Регистрация нового пользователя
 *  2.  Повторный вход (логин), проверка токена
 *  3.  Создание двух счетов; проверка списка и суммарного баланса
 *  4.  Создание пользовательских категорий расходов и доходов
 *  5.  Добавление расходов на разные категории, счета и даты
 *  6.  Добавление доходов на разные категории, счета и даты
 *  7.  Проверка изменения балансов после транзакций
 *  8.  Фильтрация расходов по диапазону дат
 *  9.  Фильтрация расходов по диапазону суммы
 * 10.  Фильтрация расходов по конкретному счёту
 * 11.  Фильтрация расходов по нескольким categoryIds
 * 12.  Фильтрация доходов по диапазону дат
 * 13.  Фильтрация доходов по categoryIds
 * 14.  Комбинированный фильтр (счёт + дата + сумма) через GET-параметры
 * 15.  Комбинированный фильтр через POST /filter (тело запроса)
 * 16.  Пагинация списка расходов
 * 17.  Статистика по категориям (summary) с фильтром по счёту и дате
 * 18.  Обновление расхода — баланс пересчитывается
 * 19.  Удаление расхода — баланс откатывается
 * 20.  Удаление дохода — баланс откатывается
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class FullUserScenarioTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository        userRepository;
    @Autowired private AccountRepository     accountRepository;
    @Autowired private ExpenseRepository     expenseRepository;
    @Autowired private IncomeRepository      incomeRepository;
    @Autowired private CategoryRepository    categoryRepository;
    @Autowired private TransferRepository    transferRepository;
    @Autowired private UserAchievementRepository userAchievementRepository;
    @Autowired private UserStreakRepository   userStreakRepository;
    @Autowired private FriendshipRepository  friendshipRepository;
    @Autowired private ContactRepository     contactRepository;
    @Autowired private UserAvatarRepository  avatarRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private NotificationSettingsRepository notificationSettingsRepository;
    @Autowired private UserCategoryOverrideRepository userCategoryOverrideRepository;

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        notificationRepository.deleteAll();
        notificationSettingsRepository.deleteAll();
        transferRepository.deleteAll();
        expenseRepository.deleteAll();
        incomeRepository.deleteAll();
        userAchievementRepository.deleteAll();
        userStreakRepository.deleteAll();
        userCategoryOverrideRepository.deleteAll();
        friendshipRepository.deleteAll();
        contactRepository.deleteAll();
        avatarRepository.deleteAll();
        categoryRepository.findAll().stream()
                .filter(c -> !c.isSystem())
                .forEach(categoryRepository::delete);
        accountRepository.deleteAll();
        userRepository.deleteAll();
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers
    // ─────────────────────────────────────────────────────────────────────────

    private String auth(String token) {
        return "Bearer " + token;
    }

    private JsonNode parse(String json) throws Exception {
        return mapper.readTree(json);
    }

    private String register(String username) throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setUsername(username);
        req.setEmail(username + "@test.com");
        req.setPassword("pass1234");
        String body = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return parse(body).get("token").asText();
    }

    private String login(String username) throws Exception {
        LoginRequest req = new LoginRequest();
        req.setUsername(username);
        req.setPassword("pass1234");
        String body = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return parse(body).get("token").asText();
    }

    private Long createAccount(String token, String name, BigDecimal balance) throws Exception {
        AccountRequest req = new AccountRequest();
        req.setName(name);
        req.setBalance(balance);
        String body = mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req))
                        .header("Authorization", auth(token)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return parse(body).get("id").asLong();
    }

    private Long createCategory(String token, String name, CategoryType type) throws Exception {
        CategoryRequest req = new CategoryRequest();
        req.setName(name);
        req.setType(type);
        String body = mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req))
                        .header("Authorization", auth(token)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return parse(body).get("id").asLong();
    }

    private Long createExpense(String token, Long accountId, Long categoryId,
                               BigDecimal amount, String comment, LocalDateTime date) throws Exception {
        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(categoryId);
        req.setAmount(amount);
        req.setComment(comment);
        req.setDate(date);
        String body = mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req))
                        .header("Authorization", auth(token)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return parse(body).get("id").asLong();
    }

    private Long createIncome(String token, Long accountId, Long categoryId,
                              BigDecimal amount, String comment, LocalDateTime date) throws Exception {
        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(categoryId);
        req.setAmount(amount);
        req.setComment(comment);
        req.setDate(date);
        String body = mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(req))
                        .header("Authorization", auth(token)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return parse(body).get("id").asLong();
    }

    private BigDecimal balance(String token, Long accountId) throws Exception {
        String body = mockMvc.perform(get("/api/accounts/{id}", accountId)
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new BigDecimal(parse(body).get("balance").asText());
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Сценарий
    // ─────────────────────────────────────────────────────────────────────────

    @Test
    void fullUserScenario() throws Exception {

        // ── 1. Регистрация ────────────────────────────────────────────────────
        String token = register("ivan");

        // ── 2. Повторный вход — тот же аккаунт ───────────────────────────────
        String loginToken = login("ivan");
        mockMvc.perform(get("/api/accounts").header("Authorization", auth(loginToken)))
                .andExpect(status().isOk());

        // ── 3. Создание двух счетов ───────────────────────────────────────────
        Long cardId    = createAccount(token, "Дебетовая карта", new BigDecimal("25000.00"));
        Long cashId    = createAccount(token, "Наличные",        new BigDecimal("5000.00"));

        mockMvc.perform(get("/api/accounts").header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/accounts/total").header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(30000.0));

        // ── 4. Создание пользовательских категорий ────────────────────────────
        Long catFood      = createCategory(token, "Продукты",   CategoryType.EXPENSE);
        Long catTransport = createCategory(token, "Транспорт",  CategoryType.EXPENSE);
        Long catEntertain = createCategory(token, "Развлечения", CategoryType.EXPENSE);
        Long catSalary    = createCategory(token, "Зарплата",   CategoryType.INCOME);
        Long catFreelance = createCategory(token, "Фриланс",    CategoryType.INCOME);

        // Все категории видны (пользовательские + системные)
        mockMvc.perform(get("/api/categories").header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Продукты')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.name == 'Зарплата')]").isNotEmpty());

        // ── 5. Расходы на разные категории / счета / даты ─────────────────────
        // Карта — февраль
        Long exp1 = createExpense(token, cardId, catFood,
                new BigDecimal("1200.00"), "Супермаркет", LocalDateTime.of(2024, 2, 5, 11, 0));
        Long exp2 = createExpense(token, cardId, catTransport,
                new BigDecimal("350.00"), "Метро и такси", LocalDateTime.of(2024, 2, 14, 9, 0));
        // Карта — март
        Long exp3 = createExpense(token, cardId, catFood,
                new BigDecimal("2200.00"), "Магазин март", LocalDateTime.of(2024, 3, 3, 12, 0));
        Long exp4 = createExpense(token, cardId, catEntertain,
                new BigDecimal("3500.00"), "Концерт", LocalDateTime.of(2024, 3, 20, 19, 0));
        // Наличные — февраль
        Long exp5 = createExpense(token, cashId, catFood,
                new BigDecimal("600.00"), "Рынок", LocalDateTime.of(2024, 2, 10, 10, 0));

        // ── 6. Доходы на разные категории / счета / даты ──────────────────────
        Long inc1 = createIncome(token, cardId, catSalary,
                new BigDecimal("80000.00"), "Зарплата февраль", LocalDateTime.of(2024, 2, 28, 9, 0));
        Long inc2 = createIncome(token, cardId, catFreelance,
                new BigDecimal("12000.00"), "Проект A", LocalDateTime.of(2024, 3, 15, 14, 0));
        Long inc3 = createIncome(token, cashId, catSalary,
                new BigDecimal("5000.00"), "Подработка", LocalDateTime.of(2024, 3, 1, 10, 0));

        // ── 7. Проверка баланса после транзакций ──────────────────────────────
        // Карта: 25000 - 1200 - 350 - 2200 - 3500 + 80000 + 12000 = 109750
        BigDecimal cardBalance = balance(token, cardId);
        assertEquals(0, cardBalance.compareTo(new BigDecimal("109750.00")),
                "Баланс карты: " + cardBalance);

        // Наличные: 5000 - 600 + 5000 = 9400
        BigDecimal cashBalance = balance(token, cashId);
        assertEquals(0, cashBalance.compareTo(new BigDecimal("9400.00")),
                "Баланс наличных: " + cashBalance);

        // ── 8. Фильтр расходов по диапазону дат ──────────────────────────────
        // Только февраль → exp1, exp2, exp5
        mockMvc.perform(get("/api/expenses")
                        .param("dateFrom", "2024-02-01")
                        .param("dateTo",   "2024-02-29")
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.totalElements").value(3));

        // Только март → exp3, exp4
        mockMvc.perform(get("/api/expenses")
                        .param("dateFrom", "2024-03-01")
                        .param("dateTo",   "2024-03-31")
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(2));

        // ── 9. Фильтр расходов по диапазону суммы ────────────────────────────
        // amountFrom=1000 amountTo=2500 → exp1 (1200) и exp3 (2200)
        mockMvc.perform(get("/api/expenses")
                        .param("amountFrom", "1000")
                        .param("amountTo",   "2500")
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));

        // amountFrom=3000 → только exp4 (3500)
        mockMvc.perform(get("/api/expenses")
                        .param("amountFrom", "3000")
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Концерт"));

        // ── 10. Фильтр расходов по счёту ─────────────────────────────────────
        // Только карта → 4 расхода
        mockMvc.perform(get("/api/expenses")
                        .param("accountId", String.valueOf(cardId))
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(4)));

        // Только наличные → 1 расход
        mockMvc.perform(get("/api/expenses")
                        .param("accountId", String.valueOf(cashId))
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Рынок"));

        // ── 11. Фильтр расходов по categoryIds ───────────────────────────────
        // Только "Транспорт" → exp2
        mockMvc.perform(get("/api/expenses")
                        .param("categoryIds", String.valueOf(catTransport))
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Метро и такси"));

        // "Продукты" + "Развлечения" → exp1, exp3, exp5, exp4
        mockMvc.perform(get("/api/expenses")
                        .param("categoryIds", String.valueOf(catFood))
                        .param("categoryIds", String.valueOf(catEntertain))
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(4)));

        // ── 12. Фильтр доходов по диапазону дат ──────────────────────────────
        // Только март → inc2, inc3
        mockMvc.perform(get("/api/incomes")
                        .param("dateFrom", "2024-03-01")
                        .param("dateTo",   "2024-03-31")
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(2));

        // ── 13. Фильтр доходов по categoryIds ────────────────────────────────
        // Только "Фриланс" → inc2
        mockMvc.perform(get("/api/incomes")
                        .param("categoryIds", String.valueOf(catFreelance))
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Проект A"));

        // ── 14. Комбинированный GET-фильтр: счёт + дата + сумма ──────────────
        // Карта, февраль, сумма до 500 → только exp2 (350)
        mockMvc.perform(get("/api/expenses")
                        .param("accountId",  String.valueOf(cardId))
                        .param("dateFrom",   "2024-02-01")
                        .param("dateTo",     "2024-02-29")
                        .param("amountTo",   "500")
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Метро и такси"));

        // ── 15. POST /filter — комбо через тело запроса ───────────────────────
        // Карта, март, категория "Продукты" → только exp3
        TransactionFilterRequest filterReq = new TransactionFilterRequest();
        filterReq.setAccountId(cardId);
        filterReq.setDateFrom(LocalDate.of(2024, 3, 1));
        filterReq.setDateTo(LocalDate.of(2024, 3, 31));
        filterReq.setCategoryIds(List.of(catFood));

        mockMvc.perform(post("/api/expenses/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(filterReq))
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Магазин март"));

        // Доходы, карта, сумма от 10000 → только inc2 (12000)
        TransactionFilterRequest incomeFilter = new TransactionFilterRequest();
        incomeFilter.setAccountId(cardId);
        incomeFilter.setAmountFrom(new BigDecimal("10000.00"));
        incomeFilter.setAmountTo(new BigDecimal("20000.00"));

        mockMvc.perform(post("/api/incomes/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(incomeFilter))
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Проект A"));

        // ── 16. Пагинация ─────────────────────────────────────────────────────
        // Всего 5 расходов; page=0 size=2 → 2 записи, totalElements=5, totalPages=3
        mockMvc.perform(get("/api/expenses")
                        .param("page", "0")
                        .param("size", "2")
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(3));

        // Последняя страница — 1 запись
        mockMvc.perform(get("/api/expenses")
                        .param("page", "2")
                        .param("size", "2")
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        // ── 17. Статистика по категориям ─────────────────────────────────────
        // Без фильтров — все транзакции; проверяем структуру и агрегаты
        // Продукты: 1200 + 2200 + 600 = 4000, transactionCount=3
        // Зарплата: 80000 + 5000 = 85000, transactionCount=2
        mockMvc.perform(get("/api/statistics/summary")
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenses").isArray())
                .andExpect(jsonPath("$.incomes").isArray())
                .andExpect(jsonPath("$.expenses[?(@.categoryName == 'Продукты' && @.totalAmount == 4000.00)]").isNotEmpty())
                .andExpect(jsonPath("$.expenses[?(@.categoryName == 'Продукты' && @.transactionCount == 3)]").isNotEmpty())
                .andExpect(jsonPath("$.incomes[?(@.categoryName == 'Зарплата' && @.totalAmount == 85000.00)]").isNotEmpty());

        // Только по карте — расходы по Продуктам: 1200 + 2200 = 3400
        mockMvc.perform(get("/api/statistics/summary")
                        .param("accountId", String.valueOf(cardId))
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenses[?(@.categoryName == 'Продукты' && @.totalAmount == 3400.00)]").isNotEmpty());

        // Только февраль — есть расходы и доходы
        mockMvc.perform(get("/api/statistics/summary")
                        .param("dateFrom", "2024-02-01")
                        .param("dateTo",   "2024-02-29")
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenses").isArray())
                .andExpect(jsonPath("$.incomes").isArray())
                .andExpect(jsonPath("$.expenses[?(@.categoryName == 'Продукты')]").isNotEmpty())
                .andExpect(jsonPath("$.incomes[?(@.categoryName == 'Зарплата')]").isNotEmpty());

        // ── 18. Обновление расхода — баланс пересчитывается ──────────────────
        // До обновления баланс карты = 109750
        // Меняем exp1: было 1200, станет 2000 → карта уменьшится на 800 → 108950
        ExpenseRequest updateReq = new ExpenseRequest();
        updateReq.setAccountId(cardId);
        updateReq.setCategoryId(catFood);
        updateReq.setAmount(new BigDecimal("2000.00"));
        updateReq.setComment("Супермаркет (обновлено)");
        updateReq.setDate(LocalDateTime.of(2024, 2, 5, 11, 0));

        mockMvc.perform(put("/api/expenses/{id}", exp1)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(mapper.writeValueAsString(updateReq))
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(2000.0))
                .andExpect(jsonPath("$.comment").value("Супермаркет (обновлено)"));

        BigDecimal afterUpdate = balance(token, cardId);
        assertEquals(0, afterUpdate.compareTo(new BigDecimal("108950.00")),
                "Баланс карты после обновления расхода: " + afterUpdate);

        // ── 19. Удаление расхода — баланс откатывается ───────────────────────
        // Удаляем exp5 (Рынок, 600, наличные): 9400 + 600 = 10000
        mockMvc.perform(delete("/api/expenses/{id}", exp5)
                        .header("Authorization", auth(token)))
                .andExpect(status().isNoContent());

        BigDecimal cashAfterDelete = balance(token, cashId);
        assertEquals(0, cashAfterDelete.compareTo(new BigDecimal("10000.00")),
                "Баланс наличных после удаления расхода: " + cashAfterDelete);

        mockMvc.perform(get("/api/expenses")
                        .param("accountId", String.valueOf(cashId))
                        .header("Authorization", auth(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        // ── 20. Удаление дохода — баланс откатывается ────────────────────────
        // Удаляем inc3 (Подработка, 5000, наличные): 10000 - 5000 = 5000
        mockMvc.perform(delete("/api/incomes/{id}", inc3)
                        .header("Authorization", auth(token)))
                .andExpect(status().isNoContent());

        BigDecimal cashFinal = balance(token, cashId);
        assertEquals(0, cashFinal.compareTo(new BigDecimal("5000.00")),
                "Баланс наличных после удаления дохода: " + cashFinal);
    }
}
