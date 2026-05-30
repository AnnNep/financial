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
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.dto.TransactionFilterRequest;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.ExpenseRepository;
import ru.annnep.financial.financial.repository.UserRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ExpenseControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository       userRepository;
    @Autowired private AccountRepository    accountRepository;
    @Autowired private ExpenseRepository    expenseRepository;
    @Autowired private CategoryRepository   categoryRepository;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private MockMvc mockMvc;

    /** Системная категория (вставлена миграцией, всегда доступна) */
    private Long systemCategoryId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        expenseRepository.deleteAll();
        categoryRepository.findAll().stream()
                .filter(c -> !c.isSystem())
                .forEach(categoryRepository::delete);
        accountRepository.deleteAll();
        userRepository.deleteAll();

        systemCategoryId = categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .filter(c -> c.getType() == ru.annnep.financial.financial.entity.CategoryType.EXPENSE)
                .findFirst()
                .orElseThrow()
                .getId();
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

    private Long createAccount(String token, String name) throws Exception {
        AccountRequest req = new AccountRequest();
        req.setName(name);
        req.setBalance(BigDecimal.ZERO);
        String body = mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private Long createUserCategory(String token, String name) throws Exception {
        CategoryRequest req = new CategoryRequest();
        req.setName(name);
        req.setType(ru.annnep.financial.financial.entity.CategoryType.EXPENSE);
        String body = mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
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

    // ── create ────────────────────────────────────────────────────────────────

    @Test
    void create_validRequest_returnsCreated() throws Exception {
        String token   = registerAndGetToken("alice");
        Long accountId = createAccount(token, "Основной");

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("500.00"));
        req.setComment("Обед");

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.amount").value(500.00))
                .andExpect(jsonPath("$.comment").value("Обед"))
                .andExpect(jsonPath("$.accountId").value(accountId))
                .andExpect(jsonPath("$.date").isNotEmpty())
                .andExpect(jsonPath("$.categoryColor").value(matchesPattern("#[0-9A-Fa-f]{6}")));
    }

    @Test
    void create_withExplicitDate_savesCorrectDate() throws Exception {
        String token   = registerAndGetToken("bob");
        Long accountId = createAccount(token, "Карта");
        LocalDateTime specificDate = LocalDateTime.of(2024, 6, 15, 12, 0, 0);

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("100.00"));
        req.setDate(specificDate);

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.date").value("2024-06-15T12:00:00"));
    }

    @Test
    void create_withUserCategory_succeeds() throws Exception {
        String token      = registerAndGetToken("carol");
        Long accountId    = createAccount(token, "Счёт");
        Long categoryId   = createUserCategory(token, "Хобби");

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(categoryId);
        req.setAmount(new BigDecimal("200.00"));

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryName").value("Хобби"))
                .andExpect(jsonPath("$.categorySystem").value(false))
                .andExpect(jsonPath("$.categoryColor").value(matchesPattern("#[0-9A-Fa-f]{6}")));
    }

    @Test
    void create_withAnotherUsersCategoryId_returnsNotFound() throws Exception {
        String token1     = registerAndGetToken("dave");
        String token2     = registerAndGetToken("eve");
        Long accountId    = createAccount(token2, "Eve счёт");
        Long categoryId   = createUserCategory(token1, "Dave private");

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(categoryId);
        req.setAmount(new BigDecimal("50.00"));

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_withAnotherUsersAccountId_returnsNotFound() throws Exception {
        String token1  = registerAndGetToken("frank");
        String token2  = registerAndGetToken("grace");
        Long accountId = createAccount(token1, "Frank счёт");

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("50.00"));

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_zeroAmount_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("henry");
        Long accountId = createAccount(token, "Счёт");

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(BigDecimal.ZERO);

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_missingCategoryId_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("iris");
        Long accountId = createAccount(token, "Счёт");

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setAmount(new BigDecimal("100.00"));

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    // ── get by id ─────────────────────────────────────────────────────────────

    @Test
    void getById_ownExpense_returnsOk() throws Exception {
        String token   = registerAndGetToken("jack");
        Long accountId = createAccount(token, "Счёт");
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("300"), null, null);

        mockMvc.perform(get("/api/expenses/{id}", expId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(expId));
    }

    @Test
    void getById_anotherUsersExpense_returnsNotFound() throws Exception {
        String token1  = registerAndGetToken("kate");
        String token2  = registerAndGetToken("liam");
        Long accountId = createAccount(token1, "Kate счёт");
        Long expId     = createExpense(token1, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        mockMvc.perform(get("/api/expenses/{id}", expId)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    // ── update ────────────────────────────────────────────────────────────────

    @Test
    void update_validRequest_returnsUpdated() throws Exception {
        String token   = registerAndGetToken("mia");
        Long accountId = createAccount(token, "Счёт");
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("999.99"));
        req.setComment("Обновлено");

        mockMvc.perform(put("/api/expenses/{id}", expId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(999.99))
                .andExpect(jsonPath("$.comment").value("Обновлено"));
    }

    @Test
    void update_withExplicitDate_changesDate() throws Exception {
        String token   = registerAndGetToken("dateupd1");
        Long accountId = createAccount(token, "Счёт");
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null,
                LocalDateTime.of(2024, 1, 1, 10, 0));

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("100"));
        req.setDate(LocalDateTime.of(2025, 6, 15, 18, 30, 0));

        mockMvc.perform(put("/api/expenses/{id}", expId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2025-06-15T18:30:00"));
    }

    @Test
    void update_withoutDate_keepsExistingDate() throws Exception {
        String token   = registerAndGetToken("dateupd2");
        Long accountId = createAccount(token, "Счёт");
        LocalDateTime originalDate = LocalDateTime.of(2024, 3, 20, 9, 0, 0);
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null, originalDate);

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("200"));
        // date не задаётся — должна остаться прежней

        mockMvc.perform(put("/api/expenses/{id}", expId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2024-03-20T09:00:00"));
    }

    @Test
    void update_anotherUsersExpense_returnsNotFound() throws Exception {
        String token1  = registerAndGetToken("noah");
        String token2  = registerAndGetToken("olivia");
        Long accountId = createAccount(token1, "Noah счёт");
        Long expId     = createExpense(token1, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        Long account2 = createAccount(token2, "Olivia счёт");
        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(account2);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("1.00"));

        mockMvc.perform(put("/api/expenses/{id}", expId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    // ── delete ────────────────────────────────────────────────────────────────

    @Test
    void delete_ownExpense_returnsNoContent() throws Exception {
        String token   = registerAndGetToken("peter");
        Long accountId = createAccount(token, "Счёт");
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("50"), null, null);

        mockMvc.perform(delete("/api/expenses/{id}", expId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/expenses/{id}", expId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_anotherUsersExpense_returnsNotFound() throws Exception {
        String token1  = registerAndGetToken("quinn");
        String token2  = registerAndGetToken("rose");
        Long accountId = createAccount(token1, "Quinn счёт");
        Long expId     = createExpense(token1, accountId, systemCategoryId, new BigDecimal("10"), null, null);

        mockMvc.perform(delete("/api/expenses/{id}", expId)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    // ── filters ───────────────────────────────────────────────────────────────

    @Test
    void filter_byAccount_returnsOnlyThatAccount() throws Exception {
        String token    = registerAndGetToken("sam");
        Long account1   = createAccount(token, "Счёт 1");
        Long account2   = createAccount(token, "Счёт 2");
        createExpense(token, account1, systemCategoryId, new BigDecimal("100"), null, null);
        createExpense(token, account1, systemCategoryId, new BigDecimal("200"), null, null);
        createExpense(token, account2, systemCategoryId, new BigDecimal("300"), null, null);

        mockMvc.perform(get("/api/expenses")
                        .param("accountId", account1.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_byCategory_returnsOnlyThatCategory() throws Exception {
        String token    = registerAndGetToken("tina");
        Long accountId  = createAccount(token, "Счёт");
        Long catId      = createUserCategory(token, "Хобби");
        createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);
        createExpense(token, accountId, catId,            new BigDecimal("200"), null, null);
        createExpense(token, accountId, catId,            new BigDecimal("300"), null, null);

        mockMvc.perform(get("/api/expenses")
                        .param("categoryId", catId.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_byExactDate_returnsOnlyThatDay() throws Exception {
        String token   = registerAndGetToken("uma");
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null,
                LocalDateTime.of(2024, 1, 10, 10, 0));
        createExpense(token, accountId, systemCategoryId, new BigDecimal("200"), null,
                LocalDateTime.of(2024, 1, 10, 20, 0));
        createExpense(token, accountId, systemCategoryId, new BigDecimal("300"), null,
                LocalDateTime.of(2024, 1, 11, 9, 0));

        mockMvc.perform(get("/api/expenses")
                        .param("date", "2024-01-10")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_byDateRange_returnsExpensesInRange() throws Exception {
        String token   = registerAndGetToken("victor");
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null,
                LocalDateTime.of(2024, 3, 1, 12, 0));
        createExpense(token, accountId, systemCategoryId, new BigDecimal("200"), null,
                LocalDateTime.of(2024, 3, 15, 12, 0));
        createExpense(token, accountId, systemCategoryId, new BigDecimal("300"), null,
                LocalDateTime.of(2024, 4, 1, 12, 0));

        mockMvc.perform(get("/api/expenses")
                        .param("dateFrom", "2024-03-01")
                        .param("dateTo",   "2024-03-31")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_byAmountRange_returnsExpensesInRange() throws Exception {
        String token   = registerAndGetToken("wendy");
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId, systemCategoryId, new BigDecimal("50"),   null, null);
        createExpense(token, accountId, systemCategoryId, new BigDecimal("500"),  null, null);
        createExpense(token, accountId, systemCategoryId, new BigDecimal("5000"), null, null);

        mockMvc.perform(get("/api/expenses")
                        .param("amountFrom", "100")
                        .param("amountTo",   "1000")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].amount").value(500.0));
    }

    @Test
    void filter_combinedFilters_returnsCorrectResult() throws Exception {
        String token    = registerAndGetToken("xander");
        Long account1   = createAccount(token, "Счёт 1");
        Long account2   = createAccount(token, "Счёт 2");
        Long catId      = createUserCategory(token, "Еда");

        // matches: account1 + catId + date=2024-05-10 + amount=300
        createExpense(token, account1, catId, new BigDecimal("300"), null,
                LocalDateTime.of(2024, 5, 10, 12, 0));
        // wrong account
        createExpense(token, account2, catId, new BigDecimal("300"), null,
                LocalDateTime.of(2024, 5, 10, 12, 0));
        // wrong category
        createExpense(token, account1, systemCategoryId, new BigDecimal("300"), null,
                LocalDateTime.of(2024, 5, 10, 12, 0));
        // wrong date
        createExpense(token, account1, catId, new BigDecimal("300"), null,
                LocalDateTime.of(2024, 5, 11, 12, 0));
        // wrong amount
        createExpense(token, account1, catId, new BigDecimal("1000"), null,
                LocalDateTime.of(2024, 5, 10, 12, 0));

        mockMvc.perform(get("/api/expenses")
                        .param("accountId",  account1.toString())
                        .param("categoryId", catId.toString())
                        .param("date",       "2024-05-10")
                        .param("amountFrom", "100")
                        .param("amountTo",   "500")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].amount").value(300.0));
    }

    @Test
    void filter_doesNotReturnOtherUsersExpenses() throws Exception {
        String token1  = registerAndGetToken("yara");
        String token2  = registerAndGetToken("zach");
        Long account1  = createAccount(token1, "Yara счёт");
        createExpense(token1, account1, systemCategoryId, new BigDecimal("999"), null, null);

        mockMvc.perform(get("/api/expenses")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void categoryOverride_reflectedInExpenseResponse() throws Exception {
        String token   = registerAndGetToken("override1");
        Long accountId = createAccount(token, "Счёт");
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        // Переименовываем системную категорию через override
        CategoryRequest overrideReq = new CategoryRequest();
        overrideReq.setName("Мои траты");
        overrideReq.setColor("#00FF00");
        overrideReq.setType(ru.annnep.financial.financial.entity.CategoryType.EXPENSE);
        mockMvc.perform(put("/api/categories/{id}", systemCategoryId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overrideReq))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // getById должен вернуть переопределённые name и color
        mockMvc.perform(get("/api/expenses/{id}", expId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryName").value("Мои траты"))
                .andExpect(jsonPath("$.categoryColor").value("#00FF00"));

        // getAll тоже
        mockMvc.perform(get("/api/expenses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].categoryName").value("Мои траты"))
                .andExpect(jsonPath("$.content[0].categoryColor").value("#00FF00"));
    }

    @Test
    void filter_withoutFilters_returnsAllOwnExpenses() throws Exception {
        String token   = registerAndGetToken("anna");
        Long accountId = createAccount(token, "Счёт");
        createExpense(token, accountId, systemCategoryId, new BigDecimal("1"),   null, null);
        createExpense(token, accountId, systemCategoryId, new BigDecimal("2"),   null, null);
        createExpense(token, accountId, systemCategoryId, new BigDecimal("3"),   null, null);

        mockMvc.perform(get("/api/expenses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)));
    }

    // ── regression: categoryId (singular) filter ──────────────────────────────

    /**
     * Баг: ?categoryId=X игнорировался (параметр назывался categoryIds),
     * в результате возвращались все расходы пользователя вместо одной категории.
     */
    @Test
    void filter_bySingularCategoryId_returnsOnlyThatCategory() throws Exception {
        String token   = registerAndGetToken("reg_exp_cat1");
        Long accountId = createAccount(token, "Счёт");
        Long catId     = createUserCategory(token, "Кофе");

        createExpense(token, accountId, catId,            new BigDecimal("150"), null, null);
        createExpense(token, accountId, catId,            new BigDecimal("200"), null, null);
        createExpense(token, accountId, systemCategoryId, new BigDecimal("999"), null, null); // не та категория

        mockMvc.perform(get("/api/expenses")
                        .param("categoryId", catId.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].categoryId").value(catId))
                .andExpect(jsonPath("$.content[1].categoryId").value(catId));
    }

    @Test
    void filter_bySingularCategoryId_doesNotLeakOtherCategories() throws Exception {
        String token   = registerAndGetToken("reg_exp_cat2");
        Long accountId = createAccount(token, "Счёт");
        Long catA      = createUserCategory(token, "Аптека");
        Long catB      = createUserCategory(token, "Такси");

        createExpense(token, accountId, catA, new BigDecimal("300"), null, null);
        createExpense(token, accountId, catB, new BigDecimal("400"), null, null);
        createExpense(token, accountId, catB, new BigDecimal("500"), null, null);

        // Запрашиваем только catA — должен вернуть ровно 1 запись
        mockMvc.perform(get("/api/expenses")
                        .param("categoryId", catA.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].categoryId").value(catA));
    }

    @Test
    void filter_byPluralCategoryIds_stillWorks() throws Exception {
        String token   = registerAndGetToken("reg_exp_cat3");
        Long accountId = createAccount(token, "Счёт");
        Long catA      = createUserCategory(token, "Еда2");
        Long catB      = createUserCategory(token, "Спорт");

        createExpense(token, accountId, catA,            new BigDecimal("100"), null, null);
        createExpense(token, accountId, catB,            new BigDecimal("200"), null, null);
        createExpense(token, accountId, systemCategoryId, new BigDecimal("300"), null, null);

        mockMvc.perform(get("/api/expenses")
                        .param("categoryIds", catA.toString())
                        .param("categoryIds", catB.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_byCategoryIdAndCategoryIds_returnsUnion() throws Exception {
        String token   = registerAndGetToken("reg_exp_cat4");
        Long accountId = createAccount(token, "Счёт");
        Long catA      = createUserCategory(token, "Кино");
        Long catB      = createUserCategory(token, "Книги");

        createExpense(token, accountId, catA,            new BigDecimal("100"), null, null);
        createExpense(token, accountId, catB,            new BigDecimal("200"), null, null);
        createExpense(token, accountId, systemCategoryId, new BigDecimal("300"), null, null);

        // categoryId=catA + categoryIds=catB → должны вернуться оба
        mockMvc.perform(get("/api/expenses")
                        .param("categoryId",  catA.toString())
                        .param("categoryIds", catB.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    // ── POST /api/expenses/filter ─────────────────────────────────────────────

    @Test
    void postFilter_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/expenses/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void postFilter_emptyBody_returnsAllOwnExpenses() throws Exception {
        String token   = registerAndGetToken("pf_exp_all");
        Long accountId = createAccount(token, "Счёт");
        createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);
        createExpense(token, accountId, systemCategoryId, new BigDecimal("200"), null, null);

        TransactionFilterRequest req = new TransactionFilterRequest();

        mockMvc.perform(post("/api/expenses/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void postFilter_byAccountId_returnsOnlyThatAccount() throws Exception {
        String token    = registerAndGetToken("pf_exp_acc");
        Long account1   = createAccount(token, "Счёт 1");
        Long account2   = createAccount(token, "Счёт 2");
        createExpense(token, account1, systemCategoryId, new BigDecimal("100"), null, null);
        createExpense(token, account1, systemCategoryId, new BigDecimal("200"), null, null);
        createExpense(token, account2, systemCategoryId, new BigDecimal("300"), null, null);

        TransactionFilterRequest req = new TransactionFilterRequest();
        req.setAccountId(account1);

        mockMvc.perform(post("/api/expenses/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].accountId").value(account1))
                .andExpect(jsonPath("$.content[1].accountId").value(account1));
    }

    @Test
    void postFilter_byDateRange_returnsExpensesInRange() throws Exception {
        String token   = registerAndGetToken("pf_exp_date");
        Long accountId = createAccount(token, "Счёт");
        createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null,
                LocalDateTime.of(2024, 5, 1, 10, 0));
        createExpense(token, accountId, systemCategoryId, new BigDecimal("200"), null,
                LocalDateTime.of(2024, 5, 15, 10, 0));
        createExpense(token, accountId, systemCategoryId, new BigDecimal("300"), null,
                LocalDateTime.of(2024, 6, 1, 10, 0)); // за пределами

        TransactionFilterRequest req = new TransactionFilterRequest();
        req.setDateFrom(LocalDate.of(2024, 5, 1));
        req.setDateTo(LocalDate.of(2024, 5, 31));

        mockMvc.perform(post("/api/expenses/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void postFilter_byAccountAndDate_combinesFilters() throws Exception {
        String token    = registerAndGetToken("pf_exp_combo");
        Long account1   = createAccount(token, "Счёт 1");
        Long account2   = createAccount(token, "Счёт 2");
        createExpense(token, account1, systemCategoryId, new BigDecimal("100"), null,
                LocalDateTime.of(2024, 3, 10, 12, 0)); // совпадает
        createExpense(token, account2, systemCategoryId, new BigDecimal("200"), null,
                LocalDateTime.of(2024, 3, 10, 12, 0)); // не тот счёт
        createExpense(token, account1, systemCategoryId, new BigDecimal("300"), null,
                LocalDateTime.of(2024, 4, 1, 12, 0));  // не та дата

        TransactionFilterRequest req = new TransactionFilterRequest();
        req.setAccountId(account1);
        req.setDateFrom(LocalDate.of(2024, 3, 1));
        req.setDateTo(LocalDate.of(2024, 3, 31));

        mockMvc.perform(post("/api/expenses/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].accountId").value(account1));
    }

    @Test
    void postFilter_byCategoryIds_returnsOnlyThoseCategories() throws Exception {
        String token   = registerAndGetToken("pf_exp_cat");
        Long accountId = createAccount(token, "Счёт");
        Long catA      = createUserCategory(token, "ПостФильтрА");
        Long catB      = createUserCategory(token, "ПостФильтрБ");

        createExpense(token, accountId, catA,            new BigDecimal("100"), null, null);
        createExpense(token, accountId, catB,            new BigDecimal("200"), null, null);
        createExpense(token, accountId, systemCategoryId, new BigDecimal("300"), null, null);

        TransactionFilterRequest req = new TransactionFilterRequest();
        req.setCategoryIds(List.of(catA, catB));

        mockMvc.perform(post("/api/expenses/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void postFilter_doesNotReturnOtherUsersExpenses() throws Exception {
        String token1   = registerAndGetToken("pf_exp_iso1");
        String token2   = registerAndGetToken("pf_exp_iso2");
        Long accountId1 = createAccount(token1, "Счёт");
        createExpense(token1, accountId1, systemCategoryId, new BigDecimal("999"), null, null);

        TransactionFilterRequest req = new TransactionFilterRequest();

        mockMvc.perform(post("/api/expenses/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    // ── balance changes ────────────────────────────────────────────────────────

    @Test
    void create_decreasesAccountBalance() throws Exception {
        String token   = registerAndGetToken("bal1");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("1000.00"));

        createExpense(token, accountId, systemCategoryId, new BigDecimal("300.00"), null, null);

        BigDecimal balance = getAccountBalance(token, accountId);
        assertEquals(0, new BigDecimal("700.00").compareTo(balance),
                "Balance should decrease by expense amount");
    }

    @Test
    void delete_restoresAccountBalance() throws Exception {
        String token   = registerAndGetToken("bal2");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("1000.00"));
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("400.00"), null, null);

        mockMvc.perform(delete("/api/expenses/{id}", expId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        BigDecimal balance = getAccountBalance(token, accountId);
        assertEquals(0, new BigDecimal("1000.00").compareTo(balance),
                "Balance should be restored after expense deletion");
    }

    @Test
    void update_sameAccount_adjustsBalanceByDifference() throws Exception {
        String token   = registerAndGetToken("bal3");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("1000.00"));
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("200.00"), null, null);
        // balance is now 800

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("500.00"));

        mockMvc.perform(put("/api/expenses/{id}", expId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        BigDecimal balance = getAccountBalance(token, accountId);
        assertEquals(0, new BigDecimal("500.00").compareTo(balance),
                "Balance should reflect updated expense amount");
    }

    @Test
    void update_differentAccount_movesBalanceCorrectly() throws Exception {
        String token    = registerAndGetToken("bal4");
        Long account1   = createAccount(token, "Счёт 1", new BigDecimal("1000.00"));
        Long account2   = createAccount(token, "Счёт 2", new BigDecimal("500.00"));
        Long expId      = createExpense(token, account1, systemCategoryId, new BigDecimal("300.00"), null, null);
        // account1 = 700, account2 = 500

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(account2);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("200.00"));

        mockMvc.perform(put("/api/expenses/{id}", expId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        assertEquals(0, new BigDecimal("1000.00").compareTo(getAccountBalance(token, account1)),
                "Old account balance should be restored");
        assertEquals(0, new BigDecimal("300.00").compareTo(getAccountBalance(token, account2)),
                "New account balance should decrease by new expense amount");
    }

    // ── недостающие тесты: авторизация update/delete ──────────────────────────

    @Test
    void update_withoutAuth_returnsUnauthorized() throws Exception {
        String token   = registerAndGetToken("upd_noauth1");
        Long accountId = createAccount(token, "Счёт");
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("200"));

        mockMvc.perform(put("/api/expenses/{id}", expId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void delete_withoutAuth_returnsUnauthorized() throws Exception {
        String token   = registerAndGetToken("del_noauth1");
        Long accountId = createAccount(token, "Счёт");
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("50"), null, null);

        mockMvc.perform(delete("/api/expenses/{id}", expId))
                .andExpect(status().isUnauthorized());
    }

    // ── недостающие тесты: валидация update ───────────────────────────────────

    @Test
    void update_withZeroAmount_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("upd_zero1");
        Long accountId = createAccount(token, "Счёт");
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(BigDecimal.ZERO);

        mockMvc.perform(put("/api/expenses/{id}", expId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_withNegativeAmount_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("upd_neg1");
        Long accountId = createAccount(token, "Счёт");
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("-50"));

        mockMvc.perform(put("/api/expenses/{id}", expId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_withMissingAccountId_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("upd_noacc1");
        Long accountId = createAccount(token, "Счёт");
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        ExpenseRequest req = new ExpenseRequest();
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("100"));

        mockMvc.perform(put("/api/expenses/{id}", expId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_withMissingCategoryId_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("upd_nocat1");
        Long accountId = createAccount(token, "Счёт");
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setAmount(new BigDecimal("100"));

        mockMvc.perform(put("/api/expenses/{id}", expId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_nonExistentId_returnsNotFound() throws Exception {
        String token   = registerAndGetToken("upd_noexist1");
        Long accountId = createAccount(token, "Счёт");

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("100"));

        mockMvc.perform(put("/api/expenses/{id}", 999_999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void update_withWrongCategoryType_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("upd_wrongcat1");
        Long accountId = createAccount(token, "Счёт");
        Long expId     = createExpense(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        Long incomeCategoryId = categoryRepository.findAll().stream()
                .filter(c -> c.isSystem() && c.getType() == ru.annnep.financial.financial.entity.CategoryType.INCOME)
                .findFirst()
                .orElseThrow()
                .getId();

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(incomeCategoryId);
        req.setAmount(new BigDecimal("100"));

        mockMvc.perform(put("/api/expenses/{id}", expId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    // ── недостающие тесты: валидация create ───────────────────────────────────

    @Test
    void create_withNegativeAmount_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("crt_neg1");
        Long accountId = createAccount(token, "Счёт");

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("-100"));

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_withMissingAccountId_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("crt_noacc1");

        ExpenseRequest req = new ExpenseRequest();
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("100"));

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_withWrongCategoryType_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("crt_wrongcat1");
        Long accountId = createAccount(token, "Счёт");

        Long incomeCategoryId = categoryRepository.findAll().stream()
                .filter(c -> c.isSystem() && c.getType() == ru.annnep.financial.financial.entity.CategoryType.INCOME)
                .findFirst()
                .orElseThrow()
                .getId();

        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(incomeCategoryId);
        req.setAmount(new BigDecimal("100"));

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    // ── helpers ───────────────────────────────────────────────────────────────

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

    private BigDecimal getAccountBalance(String token, Long accountId) throws Exception {
        String body = mockMvc.perform(get("/api/accounts/{id}", accountId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new BigDecimal(objectMapper.readTree(body).get("balance").asText());
    }
}
