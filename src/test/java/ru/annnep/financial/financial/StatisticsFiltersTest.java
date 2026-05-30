package ru.annnep.financial.financial;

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
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.ExpenseRepository;
import ru.annnep.financial.financial.repository.IncomeRepository;
import ru.annnep.financial.financial.repository.UserRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Тесты фильтров статистики: accountId, dateFrom/dateTo, categoryIds,
 * а также эндпоинта /summary и поля transactionCount.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class StatisticsFiltersTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository        userRepository;
    @Autowired private AccountRepository     accountRepository;
    @Autowired private ExpenseRepository     expenseRepository;
    @Autowired private IncomeRepository      incomeRepository;
    @Autowired private CategoryRepository    categoryRepository;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private MockMvc mockMvc;
    private Long systemExpenseCategoryId;
    private Long systemIncomeCategoryId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        expenseRepository.deleteAll();
        incomeRepository.deleteAll();
        categoryRepository.findAll().stream()
                .filter(c -> !c.isSystem())
                .forEach(categoryRepository::delete);
        accountRepository.deleteAll();
        userRepository.deleteAll();

        systemExpenseCategoryId = categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .filter(c -> c.getType() == CategoryType.EXPENSE)
                .findFirst().orElseThrow().getId();

        systemIncomeCategoryId = categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .filter(c -> c.getType() == CategoryType.INCOME)
                .findFirst().orElseThrow().getId();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private String registerAndGetToken(String username) throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setUsername(username);
        req.setEmail(username + "@example.com");
        req.setPassword("password");
        String body = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("token").asText();
    }

    private Long createAccount(String token, String name, BigDecimal balance) throws Exception {
        AccountRequest req = new AccountRequest();
        req.setName(name);
        req.setBalance(balance);
        String body = mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private Long createUserCategory(String token, String name, CategoryType type) throws Exception {
        CategoryRequest req = new CategoryRequest();
        req.setName(name);
        req.setType(type);
        String body = mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private void createExpense(String token, Long accountId, Long categoryId,
                               BigDecimal amount, LocalDateTime date) throws Exception {
        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(categoryId);
        req.setAmount(amount);
        req.setDate(date);
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    private void createIncome(String token, Long accountId, Long categoryId,
                              BigDecimal amount, LocalDateTime date) throws Exception {
        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(categoryId);
        req.setAmount(amount);
        req.setDate(date);
        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    // ── transactionCount ─────────────────────────────────────────────────────

    @Test
    void transactionCount_returnsCorrectCount() throws Exception {
        String token   = registerAndGetToken("cnt1");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("10000"));

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100"), null);
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("200"), null);
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("300"), null);

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].transactionCount").value(3));
    }

    @Test
    void transactionCount_multipleCategories_countPerCategory() throws Exception {
        String token   = registerAndGetToken("cnt2");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("10000"));
        Long cat2      = createUserCategory(token, "Транспорт", CategoryType.EXPENSE);

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100"), null);
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("200"), null);
        createExpense(token, accountId, cat2, new BigDecimal("50"), null);

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].transactionCount").value(2))  // системная — больше сумма
                .andExpect(jsonPath("$[1].transactionCount").value(1));
    }

    // ── accountId filter ─────────────────────────────────────────────────────

    @Test
    void expenses_filterByAccountId_returnsOnlyThatAccount() throws Exception {
        String token   = registerAndGetToken("acc1");
        Long account1  = createAccount(token, "Дебетовая", new BigDecimal("10000"));
        Long account2  = createAccount(token, "Наличные",  new BigDecimal("10000"));

        createExpense(token, account1, systemExpenseCategoryId, new BigDecimal("500"), null);
        createExpense(token, account1, systemExpenseCategoryId, new BigDecimal("300"), null);
        createExpense(token, account2, systemExpenseCategoryId, new BigDecimal("200"), null);

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .param("accountId", account1.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].totalAmount").value(800.0))
                .andExpect(jsonPath("$[0].transactionCount").value(2));
    }

    @Test
    void incomes_filterByAccountId_returnsOnlyThatAccount() throws Exception {
        String token   = registerAndGetToken("acc2");
        Long account1  = createAccount(token, "Карта",    new BigDecimal("0"));
        Long account2  = createAccount(token, "Копилка",  new BigDecimal("0"));

        createIncome(token, account1, systemIncomeCategoryId, new BigDecimal("10000"), null);
        createIncome(token, account2, systemIncomeCategoryId, new BigDecimal("5000"),  null);

        mockMvc.perform(get("/api/statistics/incomes/by-category")
                        .param("accountId", account2.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].totalAmount").value(5000.0));
    }

    @Test
    void expenses_noAccountId_returnsAllAccounts() throws Exception {
        String token   = registerAndGetToken("acc3");
        Long account1  = createAccount(token, "Дебетовая", new BigDecimal("10000"));
        Long account2  = createAccount(token, "Наличные",  new BigDecimal("10000"));

        createExpense(token, account1, systemExpenseCategoryId, new BigDecimal("500"), null);
        createExpense(token, account2, systemExpenseCategoryId, new BigDecimal("300"), null);

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].totalAmount").value(800.0))
                .andExpect(jsonPath("$[0].transactionCount").value(2));
    }

    // ── date filters ─────────────────────────────────────────────────────────

    @Test
    void expenses_filterByDateRange_returnsOnlyWithinRange() throws Exception {
        String token   = registerAndGetToken("date1");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("10000"));

        LocalDateTime jan = LocalDateTime.of(2024, 1, 15, 10, 0);
        LocalDateTime mar = LocalDateTime.of(2024, 3, 10, 10, 0);
        LocalDateTime sep = LocalDateTime.of(2024, 9, 5,  10, 0);

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100"), jan);
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("200"), mar);
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("300"), sep);

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .param("dateFrom", "2024-02-01")
                        .param("dateTo",   "2024-06-01")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].totalAmount").value(200.0))
                .andExpect(jsonPath("$[0].transactionCount").value(1));
    }

    @Test
    void expenses_filterByDateFrom_returnsOnlyAfter() throws Exception {
        String token   = registerAndGetToken("date2");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("10000"));

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100"),
                LocalDateTime.of(2024, 1, 1, 0, 0));
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("200"),
                LocalDateTime.of(2024, 6, 1, 0, 0));

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .param("dateFrom", "2024-03-01")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].totalAmount").value(200.0))
                .andExpect(jsonPath("$[0].transactionCount").value(1));
    }

    @Test
    void incomes_filterByDateRange_returnsOnlyWithinRange() throws Exception {
        String token   = registerAndGetToken("date3");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("0"));
        Long cat2      = createUserCategory(token, "Фриланс", CategoryType.INCOME);

        createIncome(token, accountId, systemIncomeCategoryId, new BigDecimal("50000"),
                LocalDateTime.of(2024, 1, 5, 10, 0));
        createIncome(token, accountId, cat2, new BigDecimal("15000"),
                LocalDateTime.of(2024, 4, 10, 10, 0));
        createIncome(token, accountId, systemIncomeCategoryId, new BigDecimal("50000"),
                LocalDateTime.of(2024, 8, 1, 10, 0));

        mockMvc.perform(get("/api/statistics/incomes/by-category")
                        .param("dateFrom", "2024-02-01")
                        .param("dateTo",   "2024-07-01")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].totalAmount").value(15000.0));
    }

    // ── categoryIds filter ────────────────────────────────────────────────────

    @Test
    void expenses_filterByCategoryIds_returnsOnlySelectedCategories() throws Exception {
        String token   = registerAndGetToken("catf1");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("10000"));
        Long cat1      = createUserCategory(token, "Еда",        CategoryType.EXPENSE);
        Long cat2      = createUserCategory(token, "Транспорт",  CategoryType.EXPENSE);

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100"), null);
        createExpense(token, accountId, cat1, new BigDecimal("500"), null);
        createExpense(token, accountId, cat2, new BigDecimal("200"), null);

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .param("categoryIds", cat1.toString())
                        .param("categoryIds", cat2.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void expenses_filterBySingleCategory_returnsOneEntry() throws Exception {
        String token   = registerAndGetToken("catf2");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("10000"));
        Long cat1      = createUserCategory(token, "Еда",       CategoryType.EXPENSE);

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100"), null);
        createExpense(token, accountId, cat1, new BigDecimal("500"), null);
        createExpense(token, accountId, cat1, new BigDecimal("300"), null);

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .param("categoryIds", cat1.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].totalAmount").value(800.0))
                .andExpect(jsonPath("$[0].transactionCount").value(2));
    }

    // ── /summary ──────────────────────────────────────────────────────────────

    @Test
    void summary_returnsBothExpensesAndIncomes() throws Exception {
        String token   = registerAndGetToken("sum1");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("0"));

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100"), null);
        createIncome (token, accountId, systemIncomeCategoryId,  new BigDecimal("500"), null);

        mockMvc.perform(get("/api/statistics/summary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenses", hasSize(1)))
                .andExpect(jsonPath("$.incomes",  hasSize(1)))
                .andExpect(jsonPath("$.expenses[0].totalAmount").value(100.0))
                .andExpect(jsonPath("$.incomes[0].totalAmount").value(500.0));
    }

    @Test
    void summary_filterByAccountId_appliedToBoth() throws Exception {
        String token   = registerAndGetToken("sum2");
        Long account1  = createAccount(token, "Карта",   new BigDecimal("0"));
        Long account2  = createAccount(token, "Копилка", new BigDecimal("0"));

        createExpense(token, account1, systemExpenseCategoryId, new BigDecimal("100"), null);
        createExpense(token, account2, systemExpenseCategoryId, new BigDecimal("999"), null);
        createIncome (token, account1, systemIncomeCategoryId,  new BigDecimal("500"), null);
        createIncome (token, account2, systemIncomeCategoryId,  new BigDecimal("777"), null);

        mockMvc.perform(get("/api/statistics/summary")
                        .param("accountId", account1.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenses[0].totalAmount").value(100.0))
                .andExpect(jsonPath("$.incomes[0].totalAmount").value(500.0));
    }

    @Test
    void summary_filterByDateRange_returnsOnlyWithinPeriod() throws Exception {
        String token   = registerAndGetToken("sum3");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("0"));

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100"),
                LocalDateTime.of(2024, 1, 1, 0, 0));
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("200"),
                LocalDateTime.of(2024, 6, 1, 0, 0));
        createIncome (token, accountId, systemIncomeCategoryId,  new BigDecimal("1000"),
                LocalDateTime.of(2024, 6, 15, 0, 0));

        mockMvc.perform(get("/api/statistics/summary")
                        .param("dateFrom", "2024-05-01")
                        .param("dateTo",   "2024-12-31")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenses[0].totalAmount").value(200.0))
                .andExpect(jsonPath("$.incomes[0].totalAmount").value(1000.0));
    }

    @Test
    void summary_noTransactions_returnsBothEmptyLists() throws Exception {
        String token = registerAndGetToken("sum4");

        mockMvc.perform(get("/api/statistics/summary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenses", hasSize(0)))
                .andExpect(jsonPath("$.incomes",  hasSize(0)));
    }

    @Test
    void summary_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/statistics/summary"))
                .andExpect(status().isUnauthorized());
    }

    // ── combined filters ──────────────────────────────────────────────────────

    @Test
    void expenses_filterByAccountIdAndDate_combined() throws Exception {
        String token   = registerAndGetToken("comb1");
        Long account1  = createAccount(token, "Дебетовая", new BigDecimal("10000"));
        Long account2  = createAccount(token, "Наличные",  new BigDecimal("10000"));

        createExpense(token, account1, systemExpenseCategoryId, new BigDecimal("100"),
                LocalDateTime.of(2024, 3, 1, 0, 0));
        createExpense(token, account1, systemExpenseCategoryId, new BigDecimal("200"),
                LocalDateTime.of(2024, 8, 1, 0, 0));
        createExpense(token, account2, systemExpenseCategoryId, new BigDecimal("999"),
                LocalDateTime.of(2024, 3, 15, 0, 0));

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .param("accountId", account1.toString())
                        .param("dateFrom",  "2024-01-01")
                        .param("dateTo",    "2024-06-30")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].totalAmount").value(100.0))
                .andExpect(jsonPath("$[0].transactionCount").value(1));
    }
}
