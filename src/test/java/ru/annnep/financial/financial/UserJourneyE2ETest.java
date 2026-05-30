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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Full user journey E2E test:
 *   1. Register → Login → verify token
 *   2. Create two accounts
 *   3. Create custom expense & income categories
 *   4. Add expenses on different categories / dates / accounts
 *   5. Add incomes on different categories / dates / accounts
 *   6. Filter expenses by: categoryType, date range, amount range, accountId, categoryIds, POST body
 *   7. Filter incomes by: same dimensions
 *   8. Verify balance changes on accounts
 *   9. Check statistics summary
 *  10. Delete a transaction and verify balance rollback
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class UserJourneyE2ETest {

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

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private MockMvc mockMvc;

    // System category IDs — always present after Liquibase migrations
    private Long sysExpenseCatId;
    private Long sysIncomeCatId;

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

        sysExpenseCatId = categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .filter(c -> c.getType() == CategoryType.EXPENSE)
                .findFirst().orElseThrow().getId();

        sysIncomeCatId = categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .filter(c -> c.getType() == CategoryType.INCOME)
                .findFirst().orElseThrow().getId();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private String registerAndGetToken(String username) throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setUsername(username);
        req.setEmail(username + "@example.com");
        req.setPassword("password123");
        String body = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.username").value(username))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("token").asText();
    }

    private String loginAndGetToken(String username) throws Exception {
        LoginRequest req = new LoginRequest();
        req.setUsername(username);
        req.setPassword("password123");
        String body = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("token").asText();
    }

    private Long createAccount(String token, String name, BigDecimal initialBalance) throws Exception {
        AccountRequest req = new AccountRequest();
        req.setName(name);
        req.setBalance(initialBalance);
        String body = mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.balance").value(initialBalance.doubleValue()))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private Long createCategory(String token, String name, CategoryType type) throws Exception {
        CategoryRequest req = new CategoryRequest();
        req.setName(name);
        req.setType(type);
        String body = mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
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
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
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
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private BigDecimal getAccountBalance(String token, Long accountId) throws Exception {
        String body = mockMvc.perform(get("/api/accounts/{id}", accountId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new BigDecimal(objectMapper.readTree(body).get("balance").asText());
    }

    // ── STEP 1: Register & Login ───────────────────────────────────────────────

    @Test
    void step1_registerAndLogin_tokenIsReusable() throws Exception {
        String token = registerAndGetToken("journey_user");

        // Token from registration gives access to protected endpoints
        mockMvc.perform(get("/api/accounts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // Same credentials work for login too
        String loginToken = loginAndGetToken("journey_user");
        assertNotNull(loginToken);

        mockMvc.perform(get("/api/accounts")
                        .header("Authorization", "Bearer " + loginToken))
                .andExpect(status().isOk());
    }

    // ── STEP 2: Accounts ──────────────────────────────────────────────────────

    @Test
    void step2_createAndSelectAccounts() throws Exception {
        String token = registerAndGetToken("acct_user");

        Long mainId  = createAccount(token, "Основной счёт",  new BigDecimal("10000.00"));
        Long cardId  = createAccount(token, "Кредитная карта", new BigDecimal("5000.00"));

        // Both accounts are listed
        mockMvc.perform(get("/api/accounts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // Get by ID works for both
        mockMvc.perform(get("/api/accounts/{id}", mainId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Основной счёт"))
                .andExpect(jsonPath("$.balance").value(10000.0));

        mockMvc.perform(get("/api/accounts/{id}", cardId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Кредитная карта"))
                .andExpect(jsonPath("$.balance").value(5000.0));

        // Total balance = sum of both (endpoint returns a raw BigDecimal)
        mockMvc.perform(get("/api/accounts/total")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(15000.0));
    }

    // ── STEP 3 + 4 + 5: Full transaction journey ──────────────────────────────

    @Test
    void step3to5_addTransactionsAndVerifyBalances() throws Exception {
        String token   = registerAndGetToken("tx_user");
        Long mainId    = createAccount(token, "Основной",   new BigDecimal("20000.00"));
        Long savingsId = createAccount(token, "Накопления", new BigDecimal("0.00"));

        // Custom categories
        Long foodCatId      = createCategory(token, "Продукты",  CategoryType.EXPENSE);
        Long transportCatId = createCategory(token, "Транспорт", CategoryType.EXPENSE);
        Long salaryId       = createCategory(token, "Зарплата",  CategoryType.INCOME);
        Long freelanceId    = createCategory(token, "Фриланс",   CategoryType.INCOME);

        // Add 3 expenses on mainId account
        createExpense(token, mainId, foodCatId,      new BigDecimal("1500.00"), "Супермаркет",  LocalDateTime.of(2024, 3, 1, 10, 0));
        createExpense(token, mainId, transportCatId, new BigDecimal("200.00"),  "Метро",        LocalDateTime.of(2024, 3, 5, 8, 30));
        createExpense(token, mainId, sysExpenseCatId, new BigDecimal("500.00"),  "Кафе",         LocalDateTime.of(2024, 3, 15, 14, 0));

        // Add 1 expense on savingsId account
        createExpense(token, savingsId, foodCatId,   new BigDecimal("300.00"),  "Доставка еды", LocalDateTime.of(2024, 3, 20, 19, 0));

        // Add 2 incomes on mainId account
        createIncome(token, mainId, salaryId,    new BigDecimal("50000.00"), "Зарплата март",   LocalDateTime.of(2024, 3, 10, 9, 0));
        createIncome(token, mainId, freelanceId, new BigDecimal("5000.00"),  "Проект X",        LocalDateTime.of(2024, 3, 25, 12, 0));

        // Add 1 income on savingsId
        createIncome(token, savingsId, sysIncomeCatId, new BigDecimal("10000.00"), "Перевод на накопления", LocalDateTime.of(2024, 3, 18, 11, 0));

        // Verify main account balance: 20000 - 1500 - 200 - 500 + 50000 + 5000 = 72800
        BigDecimal mainBalance = getAccountBalance(token, mainId);
        assertEquals(0, mainBalance.compareTo(new BigDecimal("72800.00")),
                "Main account balance mismatch: " + mainBalance);

        // Verify savings balance: 0 - 300 + 10000 = 9700
        BigDecimal savingsBalance = getAccountBalance(token, savingsId);
        assertEquals(0, savingsBalance.compareTo(new BigDecimal("9700.00")),
                "Savings account balance mismatch: " + savingsBalance);
    }

    // ── STEP 6: Expense filters ────────────────────────────────────────────────

    @Test
    void step6a_filterExpenses_byCategoryType() throws Exception {
        String token = registerAndGetToken("filter_type_user");
        Long accId   = createAccount(token, "Счёт", new BigDecimal("30000.00"));

        Long foodCatId = createCategory(token, "Продукты",  CategoryType.EXPENSE);
        Long salaryId  = createCategory(token, "Зарплата",  CategoryType.INCOME);

        createExpense(token, accId, foodCatId,      new BigDecimal("500.00"),  "Еда",     LocalDateTime.now());
        createExpense(token, accId, sysExpenseCatId, new BigDecimal("300.00"),  "Прочее",  LocalDateTime.now());
        createIncome( token, accId, salaryId,       new BigDecimal("10000.00"), "Работа",  LocalDateTime.now());

        // Filter GET /api/expenses?categoryType=EXPENSE → 2 expenses
        mockMvc.perform(get("/api/expenses")
                        .param("categoryType", "EXPENSE")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[?(@.categoryType == 'INCOME')]").isEmpty());
    }

    @Test
    void step6b_filterExpenses_byDateRange() throws Exception {
        String token = registerAndGetToken("filter_date_user");
        Long accId   = createAccount(token, "Счёт", new BigDecimal("30000.00"));
        Long catId   = createCategory(token, "Продукты", CategoryType.EXPENSE);

        createExpense(token, accId, catId, new BigDecimal("100.00"), "Январь",  LocalDateTime.of(2024, 1, 15, 10, 0));
        createExpense(token, accId, catId, new BigDecimal("200.00"), "Февраль", LocalDateTime.of(2024, 2, 10, 10, 0));
        createExpense(token, accId, catId, new BigDecimal("300.00"), "Март",    LocalDateTime.of(2024, 3, 20, 10, 0));
        createExpense(token, accId, catId, new BigDecimal("400.00"), "Апрель",  LocalDateTime.of(2024, 4, 5, 10, 0));

        // dateFrom=2024-02-01 dateTo=2024-03-31 → 2 items
        mockMvc.perform(get("/api/expenses")
                        .param("dateFrom", "2024-02-01")
                        .param("dateTo",   "2024-03-31")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(2));

        // Конкретная дата
        mockMvc.perform(get("/api/expenses")
                        .param("date", "2024-01-15")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Январь"));
    }

    @Test
    void step6c_filterExpenses_byAmountRange() throws Exception {
        String token = registerAndGetToken("filter_amount_user");
        Long accId   = createAccount(token, "Счёт", new BigDecimal("30000.00"));
        Long catId   = createCategory(token, "Продукты", CategoryType.EXPENSE);

        createExpense(token, accId, catId, new BigDecimal("50.00"),   "Дёшево",   LocalDateTime.now());
        createExpense(token, accId, catId, new BigDecimal("500.00"),  "Средне",   LocalDateTime.now());
        createExpense(token, accId, catId, new BigDecimal("5000.00"), "Дорого",   LocalDateTime.now());

        // amountFrom=100 amountTo=1000 → только "Средне"
        mockMvc.perform(get("/api/expenses")
                        .param("amountFrom", "100")
                        .param("amountTo",   "1000")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Средне"));

        // amountFrom=4000 → только "Дорого"
        mockMvc.perform(get("/api/expenses")
                        .param("amountFrom", "4000")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Дорого"));
    }

    @Test
    void step6d_filterExpenses_byAccountId() throws Exception {
        String token  = registerAndGetToken("filter_acc_user");
        Long acc1Id   = createAccount(token, "Счёт 1", new BigDecimal("10000.00"));
        Long acc2Id   = createAccount(token, "Счёт 2", new BigDecimal("10000.00"));
        Long catId    = createCategory(token, "Прочее", CategoryType.EXPENSE);

        createExpense(token, acc1Id, catId, new BigDecimal("100.00"), "Со счёта 1", LocalDateTime.now());
        createExpense(token, acc1Id, catId, new BigDecimal("200.00"), "Тоже 1",     LocalDateTime.now());
        createExpense(token, acc2Id, catId, new BigDecimal("300.00"), "Со счёта 2", LocalDateTime.now());

        // Filter by acc1Id → 2 items
        mockMvc.perform(get("/api/expenses")
                        .param("accountId", String.valueOf(acc1Id))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[?(@.accountId == " + acc2Id + ")]").isEmpty());

        // Filter by acc2Id → 1 item
        mockMvc.perform(get("/api/expenses")
                        .param("accountId", String.valueOf(acc2Id))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Со счёта 2"));
    }

    @Test
    void step6e_filterExpenses_byCategoryIds() throws Exception {
        String token  = registerAndGetToken("filter_cat_user");
        Long accId    = createAccount(token, "Счёт", new BigDecimal("30000.00"));
        Long foodId   = createCategory(token, "Еда",       CategoryType.EXPENSE);
        Long transId  = createCategory(token, "Транспорт", CategoryType.EXPENSE);
        Long otherCat = createCategory(token, "Прочее",    CategoryType.EXPENSE);

        createExpense(token, accId, foodId,   new BigDecimal("1000.00"), "Еда",       LocalDateTime.now());
        createExpense(token, accId, transId,  new BigDecimal("200.00"),  "Транспорт", LocalDateTime.now());
        createExpense(token, accId, otherCat, new BigDecimal("50.00"),   "Прочее",    LocalDateTime.now());

        // By one category
        mockMvc.perform(get("/api/expenses")
                        .param("categoryIds", String.valueOf(foodId))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Еда"));

        // By two categories
        mockMvc.perform(get("/api/expenses")
                        .param("categoryIds", String.valueOf(foodId))
                        .param("categoryIds", String.valueOf(transId))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void step6f_filterExpenses_postBodyFilter() throws Exception {
        String token = registerAndGetToken("post_filter_user");
        Long accId   = createAccount(token, "Счёт", new BigDecimal("30000.00"));
        Long foodId  = createCategory(token, "Еда", CategoryType.EXPENSE);

        createExpense(token, accId, foodId, new BigDecimal("150.00"), "Январь", LocalDateTime.of(2024, 1, 5, 10, 0));
        createExpense(token, accId, foodId, new BigDecimal("250.00"), "Март",   LocalDateTime.of(2024, 3, 5, 10, 0));
        createExpense(token, accId, foodId, new BigDecimal("350.00"), "Май",    LocalDateTime.of(2024, 5, 5, 10, 0));

        // POST /api/expenses/filter with date range + accountId
        TransactionFilterRequest filterReq = new TransactionFilterRequest();
        filterReq.setAccountId(accId);
        filterReq.setDateFrom(LocalDate.of(2024, 2, 1));
        filterReq.setDateTo(LocalDate.of(2024, 4, 30));

        mockMvc.perform(post("/api/expenses/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(filterReq))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Март"));

        // POST with categoryIds filter
        TransactionFilterRequest catFilter = new TransactionFilterRequest();
        catFilter.setCategoryIds(List.of(foodId));
        catFilter.setAmountFrom(new BigDecimal("200.00"));
        catFilter.setAmountTo(new BigDecimal("300.00"));

        mockMvc.perform(post("/api/expenses/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(catFilter))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Март"));
    }

    // ── STEP 7: Income filters ─────────────────────────────────────────────────

    @Test
    void step7a_filterIncomes_byDateRange() throws Exception {
        String token = registerAndGetToken("income_date_user");
        Long accId   = createAccount(token, "Счёт", new BigDecimal("0.00"));
        Long catId   = createCategory(token, "Зарплата", CategoryType.INCOME);

        createIncome(token, accId, catId, new BigDecimal("30000.00"), "Январь",  LocalDateTime.of(2024, 1, 31, 9, 0));
        createIncome(token, accId, catId, new BigDecimal("32000.00"), "Февраль", LocalDateTime.of(2024, 2, 29, 9, 0));
        createIncome(token, accId, catId, new BigDecimal("35000.00"), "Март",    LocalDateTime.of(2024, 3, 31, 9, 0));

        // Only February
        mockMvc.perform(get("/api/incomes")
                        .param("dateFrom", "2024-02-01")
                        .param("dateTo",   "2024-02-29")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Февраль"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void step7b_filterIncomes_byCategoryIds() throws Exception {
        String token    = registerAndGetToken("income_cat_user");
        Long accId      = createAccount(token, "Счёт", new BigDecimal("0.00"));
        Long salaryId   = createCategory(token, "Зарплата",   CategoryType.INCOME);
        Long freelanceId = createCategory(token, "Фриланс",   CategoryType.INCOME);
        Long giftId     = createCategory(token, "Подарки",    CategoryType.INCOME);

        createIncome(token, accId, salaryId,    new BigDecimal("50000.00"), "Работа",   LocalDateTime.now());
        createIncome(token, accId, freelanceId, new BigDecimal("15000.00"), "Фриланс",  LocalDateTime.now());
        createIncome(token, accId, giftId,      new BigDecimal("3000.00"),  "Подарок",  LocalDateTime.now());

        // Filter by salaryId + freelanceId
        mockMvc.perform(get("/api/incomes")
                        .param("categoryIds", String.valueOf(salaryId))
                        .param("categoryIds", String.valueOf(freelanceId))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[?(@.categoryId == " + giftId + ")]").isEmpty());
    }

    @Test
    void step7c_filterIncomes_byAmountRange() throws Exception {
        String token  = registerAndGetToken("income_amount_user");
        Long accId    = createAccount(token, "Счёт", new BigDecimal("0.00"));
        Long catId    = createCategory(token, "Прочие доходы", CategoryType.INCOME);

        createIncome(token, accId, catId, new BigDecimal("500.00"),    "Мелкий",   LocalDateTime.now());
        createIncome(token, accId, catId, new BigDecimal("5000.00"),   "Средний",  LocalDateTime.now());
        createIncome(token, accId, catId, new BigDecimal("50000.00"),  "Крупный",  LocalDateTime.now());

        // Only mid-range: 1000–10000
        mockMvc.perform(get("/api/incomes")
                        .param("amountFrom", "1000")
                        .param("amountTo",   "10000")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Средний"));
    }

    @Test
    void step7d_filterIncomes_postBodyWithAccountAndDateRange() throws Exception {
        String token  = registerAndGetToken("income_post_user");
        Long acc1Id   = createAccount(token, "Карта",    new BigDecimal("0.00"));
        Long acc2Id   = createAccount(token, "Наличные", new BigDecimal("0.00"));
        Long catId    = createCategory(token, "Работа",  CategoryType.INCOME);

        createIncome(token, acc1Id, catId, new BigDecimal("20000.00"), "Карта март",    LocalDateTime.of(2024, 3, 10, 9, 0));
        createIncome(token, acc1Id, catId, new BigDecimal("20000.00"), "Карта апрель",  LocalDateTime.of(2024, 4, 10, 9, 0));
        createIncome(token, acc2Id, catId, new BigDecimal("5000.00"),  "Наличные март", LocalDateTime.of(2024, 3, 15, 9, 0));

        // POST filter: acc1Id + March only
        TransactionFilterRequest req = new TransactionFilterRequest();
        req.setAccountId(acc1Id);
        req.setDateFrom(LocalDate.of(2024, 3, 1));
        req.setDateTo(LocalDate.of(2024, 3, 31));

        mockMvc.perform(post("/api/incomes/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Карта март"));
    }

    // ── STEP 8: Pagination ────────────────────────────────────────────────────

    @Test
    void step8_pagination_correctPageSizeAndTotalElements() throws Exception {
        String token = registerAndGetToken("page_user");
        Long accId   = createAccount(token, "Счёт", new BigDecimal("50000.00"));
        Long catId   = createCategory(token, "Расходы", CategoryType.EXPENSE);

        // Create 7 expenses
        for (int i = 1; i <= 7; i++) {
            createExpense(token, accId, catId, new BigDecimal(i * 100), "Расход " + i, LocalDateTime.now());
        }

        // Page 0, size 3 → 3 items, totalElements=7
        mockMvc.perform(get("/api/expenses")
                        .param("page", "0")
                        .param("size", "3")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.totalElements").value(7))
                .andExpect(jsonPath("$.totalPages").value(3));

        // Page 2, size 3 → 1 item (last page)
        mockMvc.perform(get("/api/expenses")
                        .param("page", "2")
                        .param("size", "3")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));
    }

    // ── STEP 9: Statistics ────────────────────────────────────────────────────

    @Test
    void step9_statistics_summaryAggregatesByCategory() throws Exception {
        String token   = registerAndGetToken("stats_user");
        Long accId     = createAccount(token, "Счёт", new BigDecimal("100000.00"));
        Long foodId    = createCategory(token, "Еда",       CategoryType.EXPENSE);
        Long transId   = createCategory(token, "Транспорт", CategoryType.EXPENSE);
        Long salaryId  = createCategory(token, "Зарплата",  CategoryType.INCOME);

        createExpense(token, accId, foodId,   new BigDecimal("1000.00"), "Еда 1", LocalDateTime.of(2024, 3, 5,  10, 0));
        createExpense(token, accId, foodId,   new BigDecimal("2000.00"), "Еда 2", LocalDateTime.of(2024, 3, 10, 10, 0));
        createExpense(token, accId, transId,  new BigDecimal("500.00"),  "Метро", LocalDateTime.of(2024, 3, 7,  10, 0));
        createIncome( token, accId, salaryId, new BigDecimal("50000.00"), "Зп",   LocalDateTime.of(2024, 3, 1,  9,  0));

        // GET /api/statistics/summary — unified dashboard
        mockMvc.perform(get("/api/statistics/summary")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenses").isArray())
                .andExpect(jsonPath("$.incomes").isArray())
                .andExpect(jsonPath("$.expenses[?(@.totalAmount == 3000.00)]").isNotEmpty())
                .andExpect(jsonPath("$.incomes[?(@.totalAmount == 50000.00)]").isNotEmpty());

        // Filter statistics by date range
        mockMvc.perform(get("/api/statistics/summary")
                        .param("dateFrom", "2024-03-01")
                        .param("dateTo",   "2024-03-31")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenses").isArray())
                .andExpect(jsonPath("$.incomes").isArray());

        // Filter statistics by accountId
        mockMvc.perform(get("/api/statistics/summary")
                        .param("accountId", String.valueOf(accId))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expenses").isArray());
    }

    // ── STEP 10: Delete transaction and balance rollback ──────────────────────

    @Test
    void step10_deleteExpense_rollsBackBalance() throws Exception {
        String token = registerAndGetToken("delete_user");
        Long accId   = createAccount(token, "Счёт", new BigDecimal("10000.00"));
        Long catId   = createCategory(token, "Расходы", CategoryType.EXPENSE);

        Long expId = createExpense(token, accId, catId, new BigDecimal("2000.00"), "Расход", LocalDateTime.now());

        // Balance after expense: 10000 - 2000 = 8000
        BigDecimal afterExpense = getAccountBalance(token, accId);
        assertEquals(0, afterExpense.compareTo(new BigDecimal("8000.00")),
                "Balance after expense: " + afterExpense);

        // Delete the expense
        mockMvc.perform(delete("/api/expenses/{id}", expId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Balance restored to 10000
        BigDecimal afterDelete = getAccountBalance(token, accId);
        assertEquals(0, afterDelete.compareTo(new BigDecimal("10000.00")),
                "Balance after delete: " + afterDelete);

        // Expense no longer in list
        mockMvc.perform(get("/api/expenses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void step10_deleteIncome_rollsBackBalance() throws Exception {
        String token = registerAndGetToken("delete_income_user");
        Long accId   = createAccount(token, "Счёт", new BigDecimal("5000.00"));
        Long catId   = createCategory(token, "Доходы", CategoryType.INCOME);

        Long incId = createIncome(token, accId, catId, new BigDecimal("15000.00"), "Доход", LocalDateTime.now());

        // Balance after income: 5000 + 15000 = 20000
        BigDecimal afterIncome = getAccountBalance(token, accId);
        assertEquals(0, afterIncome.compareTo(new BigDecimal("20000.00")),
                "Balance after income: " + afterIncome);

        // Delete the income
        mockMvc.perform(delete("/api/incomes/{id}", incId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Balance restored to 5000
        BigDecimal afterDelete = getAccountBalance(token, accId);
        assertEquals(0, afterDelete.compareTo(new BigDecimal("5000.00")),
                "Balance after delete: " + afterDelete);
    }

    // ── STEP 11: Data isolation between users ─────────────────────────────────

    @Test
    void step11_dataIsolation_usersCannotSeeEachOthersTransactions() throws Exception {
        String alice = registerAndGetToken("alice_journey");
        String bob   = registerAndGetToken("bob_journey");

        Long aliceAcc = createAccount(alice, "Alice счёт", new BigDecimal("10000.00"));
        Long bobAcc   = createAccount(bob,   "Bob счёт",   new BigDecimal("10000.00"));

        Long aliceCat = createCategory(alice, "Alice еда", CategoryType.EXPENSE);
        Long bobCat   = createCategory(bob,   "Bob еда",   CategoryType.EXPENSE);

        createExpense(alice, aliceAcc, aliceCat, new BigDecimal("500.00"), "Alice", LocalDateTime.now());
        createExpense(bob,   bobAcc,   bobCat,   new BigDecimal("700.00"), "Bob",   LocalDateTime.now());

        // Alice sees only her own expense
        mockMvc.perform(get("/api/expenses")
                        .header("Authorization", "Bearer " + alice))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Alice"));

        // Bob sees only his own expense
        mockMvc.perform(get("/api/expenses")
                        .header("Authorization", "Bearer " + bob))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Bob"));

        // Alice cannot access Bob's account
        mockMvc.perform(get("/api/accounts/{id}", bobAcc)
                        .header("Authorization", "Bearer " + alice))
                .andExpect(status().isNotFound());
    }

    // ── STEP 12: Combined multi-filter scenario ───────────────────────────────

    @Test
    void step12_combinedFilters_accountAndDateAndAmount() throws Exception {
        String token = registerAndGetToken("combined_filter_user");
        Long acc1Id  = createAccount(token, "Карта",    new BigDecimal("30000.00"));
        Long acc2Id  = createAccount(token, "Наличные", new BigDecimal("10000.00"));
        Long catId   = createCategory(token, "Расходы", CategoryType.EXPENSE);

        createExpense(token, acc1Id, catId, new BigDecimal("100.00"),  "Карта малая",   LocalDateTime.of(2024, 5, 5,  10, 0));
        createExpense(token, acc1Id, catId, new BigDecimal("1500.00"), "Карта средняя", LocalDateTime.of(2024, 5, 10, 10, 0));
        createExpense(token, acc1Id, catId, new BigDecimal("8000.00"), "Карта крупная", LocalDateTime.of(2024, 6, 1,  10, 0));
        createExpense(token, acc2Id, catId, new BigDecimal("500.00"),  "Наличные",      LocalDateTime.of(2024, 5, 8,  10, 0));

        // acc1Id + May + amount 500-3000 → только "Карта средняя"
        mockMvc.perform(get("/api/expenses")
                        .param("accountId",   String.valueOf(acc1Id))
                        .param("dateFrom",    "2024-05-01")
                        .param("dateTo",      "2024-05-31")
                        .param("amountFrom",  "500")
                        .param("amountTo",    "3000")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].comment").value("Карта средняя"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    // ── STEP 13: by-category endpoint ─────────────────────────────────────────

    @Test
    void step13_byCategoryEndpoint_returnsOnlyThatCategory() throws Exception {
        String token  = registerAndGetToken("bycat_user");
        Long accId    = createAccount(token, "Счёт", new BigDecimal("30000.00"));
        Long foodId   = createCategory(token, "Еда",       CategoryType.EXPENSE);
        Long transId  = createCategory(token, "Транспорт", CategoryType.EXPENSE);

        createExpense(token, accId, foodId,  new BigDecimal("300.00"), "Продукты", LocalDateTime.now());
        createExpense(token, accId, foodId,  new BigDecimal("200.00"), "Кафе",     LocalDateTime.now());
        createExpense(token, accId, transId, new BigDecimal("100.00"), "Метро",    LocalDateTime.now());

        // GET /api/expenses/by-category/{foodId} → 2 items
        mockMvc.perform(get("/api/expenses/by-category/{categoryId}", foodId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[?(@.categoryId == " + transId + ")]").isEmpty());

        // GET /api/incomes/by-category with income category
        Long salaryId = createCategory(token, "Зарплата", CategoryType.INCOME);
        Long giftId   = createCategory(token, "Подарки",  CategoryType.INCOME);
        createIncome(token, accId, salaryId, new BigDecimal("50000.00"), "Зп",      LocalDateTime.now());
        createIncome(token, accId, salaryId, new BigDecimal("10000.00"), "Премия",  LocalDateTime.now());
        createIncome(token, accId, giftId,   new BigDecimal("5000.00"),  "Подарок", LocalDateTime.now());

        mockMvc.perform(get("/api/incomes/by-category/{categoryId}", salaryId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[?(@.categoryId == " + giftId + ")]").isEmpty());
    }
}
