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
import ru.annnep.financial.financial.dto.IncomeRequest;
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.dto.TransactionFilterRequest;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.IncomeRepository;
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
class IncomeControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository       userRepository;
    @Autowired private AccountRepository    accountRepository;
    @Autowired private IncomeRepository     incomeRepository;
    @Autowired private CategoryRepository   categoryRepository;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private MockMvc mockMvc;
    private Long systemCategoryId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        incomeRepository.deleteAll();
        categoryRepository.findAll().stream()
                .filter(c -> !c.isSystem())
                .forEach(categoryRepository::delete);
        accountRepository.deleteAll();
        userRepository.deleteAll();

        systemCategoryId = categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .filter(c -> c.getType() == ru.annnep.financial.financial.entity.CategoryType.INCOME)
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

    private Long createAccount(String token, String name) throws Exception {
        return createAccount(token, name, BigDecimal.ZERO);
    }

    private Long createUserCategory(String token, String name) throws Exception {
        CategoryRequest req = new CategoryRequest();
        req.setName(name);
        req.setType(ru.annnep.financial.financial.entity.CategoryType.INCOME);
        String body = mockMvc.perform(post("/api/categories")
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

    // ── create ────────────────────────────────────────────────────────────────

    @Test
    void create_validRequest_returnsCreated() throws Exception {
        String token   = registerAndGetToken("alice");
        Long accountId = createAccount(token, "Основной");

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("5000.00"));
        req.setComment("Зарплата");

        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.amount").value(5000.00))
                .andExpect(jsonPath("$.comment").value("Зарплата"))
                .andExpect(jsonPath("$.accountId").value(accountId))
                .andExpect(jsonPath("$.date").isNotEmpty())
                .andExpect(jsonPath("$.categoryColor").value(matchesPattern("#[0-9A-Fa-f]{6}")));
    }

    @Test
    void create_withExplicitDate_savesCorrectDate() throws Exception {
        String token   = registerAndGetToken("bob");
        Long accountId = createAccount(token, "Карта");
        LocalDateTime specificDate = LocalDateTime.of(2024, 6, 15, 12, 0, 0);

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("1000.00"));
        req.setDate(specificDate);

        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.date").value("2024-06-15T12:00:00"));
    }

    @Test
    void create_withUserCategory_succeeds() throws Exception {
        String token    = registerAndGetToken("carol");
        Long accountId  = createAccount(token, "Счёт");
        Long categoryId = createUserCategory(token, "Фриланс");

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(categoryId);
        req.setAmount(new BigDecimal("3000.00"));

        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.categoryName").value("Фриланс"))
                .andExpect(jsonPath("$.categorySystem").value(false))
                .andExpect(jsonPath("$.categoryColor").value(matchesPattern("#[0-9A-Fa-f]{6}")));
    }

    @Test
    void create_withAnotherUsersCategoryId_returnsNotFound() throws Exception {
        String token1   = registerAndGetToken("dave");
        String token2   = registerAndGetToken("eve");
        Long accountId  = createAccount(token2, "Eve счёт");
        Long categoryId = createUserCategory(token1, "Dave private");

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(categoryId);
        req.setAmount(new BigDecimal("500.00"));

        mockMvc.perform(post("/api/incomes")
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

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("500.00"));

        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_zeroAmount_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("henry");
        Long accountId = createAccount(token, "Счёт");

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(BigDecimal.ZERO);

        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_missingCategoryId_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("iris");
        Long accountId = createAccount(token, "Счёт");

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setAmount(new BigDecimal("1000.00"));

        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    // ── balance changes ────────────────────────────────────────────────────────

    @Test
    void create_increasesAccountBalance() throws Exception {
        String token   = registerAndGetToken("bal1");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("1000.00"));

        createIncome(token, accountId, systemCategoryId, new BigDecimal("500.00"), null, null);

        BigDecimal balance = getAccountBalance(token, accountId);
        assertEquals(0, new BigDecimal("1500.00").compareTo(balance),
                "Balance should increase by income amount");
    }

    @Test
    void delete_decreasesAccountBalance() throws Exception {
        String token   = registerAndGetToken("bal2");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("1000.00"));
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("500.00"), null, null);
        // balance is now 1500

        mockMvc.perform(delete("/api/incomes/{id}", incomeId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        BigDecimal balance = getAccountBalance(token, accountId);
        assertEquals(0, new BigDecimal("1000.00").compareTo(balance),
                "Balance should be restored after income deletion");
    }

    @Test
    void update_sameAccount_adjustsBalanceByDifference() throws Exception {
        String token   = registerAndGetToken("bal3");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("1000.00"));
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("200.00"), null, null);
        // balance is now 1200

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("500.00"));

        mockMvc.perform(put("/api/incomes/{id}", incomeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        BigDecimal balance = getAccountBalance(token, accountId);
        assertEquals(0, new BigDecimal("1500.00").compareTo(balance),
                "Balance should reflect updated income amount");
    }

    @Test
    void update_differentAccount_movesBalanceCorrectly() throws Exception {
        String token  = registerAndGetToken("bal4");
        Long account1 = createAccount(token, "Счёт 1", new BigDecimal("1000.00"));
        Long account2 = createAccount(token, "Счёт 2", new BigDecimal("500.00"));
        Long incomeId = createIncome(token, account1, systemCategoryId, new BigDecimal("300.00"), null, null);
        // account1 = 1300, account2 = 500

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(account2);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("200.00"));

        mockMvc.perform(put("/api/incomes/{id}", incomeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        assertEquals(0, new BigDecimal("1000.00").compareTo(getAccountBalance(token, account1)),
                "Old account balance should be restored");
        assertEquals(0, new BigDecimal("700.00").compareTo(getAccountBalance(token, account2)),
                "New account balance should increase by new income amount");
    }

    // ── get by id ─────────────────────────────────────────────────────────────

    @Test
    void getById_ownIncome_returnsOk() throws Exception {
        String token   = registerAndGetToken("jack");
        Long accountId = createAccount(token, "Счёт");
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("300"), null, null);

        mockMvc.perform(get("/api/incomes/{id}", incomeId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(incomeId));
    }

    @Test
    void getById_anotherUsersIncome_returnsNotFound() throws Exception {
        String token1  = registerAndGetToken("kate");
        String token2  = registerAndGetToken("liam");
        Long accountId = createAccount(token1, "Kate счёт");
        Long incomeId  = createIncome(token1, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        mockMvc.perform(get("/api/incomes/{id}", incomeId)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    // ── update ────────────────────────────────────────────────────────────────

    @Test
    void update_validRequest_returnsUpdated() throws Exception {
        String token   = registerAndGetToken("mia");
        Long accountId = createAccount(token, "Счёт");
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("999.99"));
        req.setComment("Обновлено");

        mockMvc.perform(put("/api/incomes/{id}", incomeId)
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
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("100"), null,
                LocalDateTime.of(2024, 1, 1, 10, 0));

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("100"));
        req.setDate(LocalDateTime.of(2025, 6, 15, 18, 30, 0));

        mockMvc.perform(put("/api/incomes/{id}", incomeId)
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
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("100"), null, originalDate);

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("200"));
        // date не задаётся — должна остаться прежней

        mockMvc.perform(put("/api/incomes/{id}", incomeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2024-03-20T09:00:00"));
    }

    @Test
    void update_anotherUsersIncome_returnsNotFound() throws Exception {
        String token1  = registerAndGetToken("noah");
        String token2  = registerAndGetToken("olivia");
        Long accountId = createAccount(token1, "Noah счёт");
        Long incomeId  = createIncome(token1, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        Long account2  = createAccount(token2, "Olivia счёт");
        IncomeRequest req = new IncomeRequest();
        req.setAccountId(account2);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("1.00"));

        mockMvc.perform(put("/api/incomes/{id}", incomeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    // ── delete ────────────────────────────────────────────────────────────────

    @Test
    void delete_ownIncome_returnsNoContent() throws Exception {
        String token   = registerAndGetToken("peter");
        Long accountId = createAccount(token, "Счёт");
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("50"), null, null);

        mockMvc.perform(delete("/api/incomes/{id}", incomeId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/incomes/{id}", incomeId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_anotherUsersIncome_returnsNotFound() throws Exception {
        String token1  = registerAndGetToken("quinn");
        String token2  = registerAndGetToken("rose");
        Long accountId = createAccount(token1, "Quinn счёт");
        Long incomeId  = createIncome(token1, accountId, systemCategoryId, new BigDecimal("10"), null, null);

        mockMvc.perform(delete("/api/incomes/{id}", incomeId)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    // ── filters ───────────────────────────────────────────────────────────────

    @Test
    void filter_byAccount_returnsOnlyThatAccount() throws Exception {
        String token  = registerAndGetToken("sam");
        Long account1 = createAccount(token, "Счёт 1");
        Long account2 = createAccount(token, "Счёт 2");
        createIncome(token, account1, systemCategoryId, new BigDecimal("100"), null, null);
        createIncome(token, account1, systemCategoryId, new BigDecimal("200"), null, null);
        createIncome(token, account2, systemCategoryId, new BigDecimal("300"), null, null);

        mockMvc.perform(get("/api/incomes")
                        .param("accountId", account1.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_byCategory_returnsOnlyThatCategory() throws Exception {
        String token   = registerAndGetToken("tina");
        Long accountId = createAccount(token, "Счёт");
        Long catId     = createUserCategory(token, "Фриланс");
        createIncome(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);
        createIncome(token, accountId, catId,            new BigDecimal("200"), null, null);
        createIncome(token, accountId, catId,            new BigDecimal("300"), null, null);

        mockMvc.perform(get("/api/incomes")
                        .param("categoryId", catId.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_byExactDate_returnsOnlyThatDay() throws Exception {
        String token   = registerAndGetToken("uma");
        Long accountId = createAccount(token, "Счёт");

        createIncome(token, accountId, systemCategoryId, new BigDecimal("100"), null,
                LocalDateTime.of(2024, 1, 10, 10, 0));
        createIncome(token, accountId, systemCategoryId, new BigDecimal("200"), null,
                LocalDateTime.of(2024, 1, 10, 20, 0));
        createIncome(token, accountId, systemCategoryId, new BigDecimal("300"), null,
                LocalDateTime.of(2024, 1, 11, 9, 0));

        mockMvc.perform(get("/api/incomes")
                        .param("date", "2024-01-10")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_byDateRange_returnsIncomesInRange() throws Exception {
        String token   = registerAndGetToken("victor");
        Long accountId = createAccount(token, "Счёт");

        createIncome(token, accountId, systemCategoryId, new BigDecimal("100"), null,
                LocalDateTime.of(2024, 3, 1, 12, 0));
        createIncome(token, accountId, systemCategoryId, new BigDecimal("200"), null,
                LocalDateTime.of(2024, 3, 15, 12, 0));
        createIncome(token, accountId, systemCategoryId, new BigDecimal("300"), null,
                LocalDateTime.of(2024, 4, 1, 12, 0));

        mockMvc.perform(get("/api/incomes")
                        .param("dateFrom", "2024-03-01")
                        .param("dateTo",   "2024-03-31")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_byAmountRange_returnsIncomesInRange() throws Exception {
        String token   = registerAndGetToken("wendy");
        Long accountId = createAccount(token, "Счёт");

        createIncome(token, accountId, systemCategoryId, new BigDecimal("50"),   null, null);
        createIncome(token, accountId, systemCategoryId, new BigDecimal("500"),  null, null);
        createIncome(token, accountId, systemCategoryId, new BigDecimal("5000"), null, null);

        mockMvc.perform(get("/api/incomes")
                        .param("amountFrom", "100")
                        .param("amountTo",   "1000")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].amount").value(500.0));
    }

    @Test
    void filter_combinedFilters_returnsCorrectResult() throws Exception {
        String token  = registerAndGetToken("xander");
        Long account1 = createAccount(token, "Счёт 1");
        Long account2 = createAccount(token, "Счёт 2");
        Long catId    = createUserCategory(token, "Зарплата");

        // matches: account1 + catId + date=2024-05-10 + amount=300
        createIncome(token, account1, catId, new BigDecimal("300"), null,
                LocalDateTime.of(2024, 5, 10, 12, 0));
        // wrong account
        createIncome(token, account2, catId, new BigDecimal("300"), null,
                LocalDateTime.of(2024, 5, 10, 12, 0));
        // wrong category
        createIncome(token, account1, systemCategoryId, new BigDecimal("300"), null,
                LocalDateTime.of(2024, 5, 10, 12, 0));
        // wrong date
        createIncome(token, account1, catId, new BigDecimal("300"), null,
                LocalDateTime.of(2024, 5, 11, 12, 0));
        // wrong amount
        createIncome(token, account1, catId, new BigDecimal("1000"), null,
                LocalDateTime.of(2024, 5, 10, 12, 0));

        mockMvc.perform(get("/api/incomes")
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
    void filter_doesNotReturnOtherUsersIncomes() throws Exception {
        String token1  = registerAndGetToken("yara");
        String token2  = registerAndGetToken("zach");
        Long account1  = createAccount(token1, "Yara счёт");
        createIncome(token1, account1, systemCategoryId, new BigDecimal("999"), null, null);

        mockMvc.perform(get("/api/incomes")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void categoryOverride_reflectedInIncomeResponse() throws Exception {
        String token   = registerAndGetToken("override1");
        Long accountId = createAccount(token, "Счёт");
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        // Переименовываем системную категорию через override
        CategoryRequest overrideReq = new CategoryRequest();
        overrideReq.setName("Мой доход");
        overrideReq.setColor("#FF0000");
        overrideReq.setType(ru.annnep.financial.financial.entity.CategoryType.INCOME);
        mockMvc.perform(put("/api/categories/{id}", systemCategoryId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overrideReq))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // getById должен вернуть переопределённые name и color
        mockMvc.perform(get("/api/incomes/{id}", incomeId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categoryName").value("Мой доход"))
                .andExpect(jsonPath("$.categoryColor").value("#FF0000"));

        // getAll тоже
        mockMvc.perform(get("/api/incomes")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].categoryName").value("Мой доход"))
                .andExpect(jsonPath("$.content[0].categoryColor").value("#FF0000"));
    }

    @Test
    void filter_withoutFilters_returnsAllOwnIncomes() throws Exception {
        String token   = registerAndGetToken("anna");
        Long accountId = createAccount(token, "Счёт");
        createIncome(token, accountId, systemCategoryId, new BigDecimal("1"), null, null);
        createIncome(token, accountId, systemCategoryId, new BigDecimal("2"), null, null);
        createIncome(token, accountId, systemCategoryId, new BigDecimal("3"), null, null);

        mockMvc.perform(get("/api/incomes")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)));
    }

    // ── regression: categoryId (singular) filter ──────────────────────────────

    /**
     * Баг: ?categoryId=X игнорировался (параметр назывался categoryIds),
     * в результате возвращались все доходы пользователя вместо одной категории.
     */
    @Test
    void filter_bySingularCategoryId_returnsOnlyThatCategory() throws Exception {
        String token   = registerAndGetToken("reg_inc_cat1");
        Long accountId = createAccount(token, "Счёт");
        Long catId     = createUserCategory(token, "Фриланс2");

        createIncome(token, accountId, catId,            new BigDecimal("5000"), null, null);
        createIncome(token, accountId, catId,            new BigDecimal("3000"), null, null);
        createIncome(token, accountId, systemCategoryId, new BigDecimal("9999"), null, null); // не та категория

        mockMvc.perform(get("/api/incomes")
                        .param("categoryId", catId.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].categoryId").value(catId))
                .andExpect(jsonPath("$.content[1].categoryId").value(catId));
    }

    @Test
    void filter_bySingularCategoryId_doesNotLeakOtherCategories() throws Exception {
        String token   = registerAndGetToken("reg_inc_cat2");
        Long accountId = createAccount(token, "Счёт");
        Long catA      = createUserCategory(token, "Дивиденды");
        Long catB      = createUserCategory(token, "Аренда");

        createIncome(token, accountId, catA, new BigDecimal("1000"), null, null);
        createIncome(token, accountId, catB, new BigDecimal("2000"), null, null);
        createIncome(token, accountId, catB, new BigDecimal("3000"), null, null);

        mockMvc.perform(get("/api/incomes")
                        .param("categoryId", catA.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].categoryId").value(catA));
    }

    @Test
    void filter_byPluralCategoryIds_stillWorks() throws Exception {
        String token   = registerAndGetToken("reg_inc_cat3");
        Long accountId = createAccount(token, "Счёт");
        Long catA      = createUserCategory(token, "Зарплата2");
        Long catB      = createUserCategory(token, "Премия");

        createIncome(token, accountId, catA,            new BigDecimal("50000"), null, null);
        createIncome(token, accountId, catB,            new BigDecimal("10000"), null, null);
        createIncome(token, accountId, systemCategoryId, new BigDecimal("500"),  null, null);

        mockMvc.perform(get("/api/incomes")
                        .param("categoryIds", catA.toString())
                        .param("categoryIds", catB.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_byCategoryIdAndCategoryIds_returnsUnion() throws Exception {
        String token   = registerAndGetToken("reg_inc_cat4");
        Long accountId = createAccount(token, "Счёт");
        Long catA      = createUserCategory(token, "Кэшбэк");
        Long catB      = createUserCategory(token, "Вклад");

        createIncome(token, accountId, catA,            new BigDecimal("100"),  null, null);
        createIncome(token, accountId, catB,            new BigDecimal("5000"), null, null);
        createIncome(token, accountId, systemCategoryId, new BigDecimal("999"), null, null);

        mockMvc.perform(get("/api/incomes")
                        .param("categoryId",  catA.toString())
                        .param("categoryIds", catB.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    // ── POST /api/incomes/filter ──────────────────────────────────────────────

    @Test
    void postFilter_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/incomes/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void postFilter_emptyBody_returnsAllOwnIncomes() throws Exception {
        String token   = registerAndGetToken("pf_inc_all");
        Long accountId = createAccount(token, "Счёт");
        createIncome(token, accountId, systemCategoryId, new BigDecimal("1000"), null, null);
        createIncome(token, accountId, systemCategoryId, new BigDecimal("2000"), null, null);

        TransactionFilterRequest req = new TransactionFilterRequest();

        mockMvc.perform(post("/api/incomes/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void postFilter_byAccountId_returnsOnlyThatAccount() throws Exception {
        String token    = registerAndGetToken("pf_inc_acc");
        Long account1   = createAccount(token, "Счёт 1");
        Long account2   = createAccount(token, "Счёт 2");
        createIncome(token, account1, systemCategoryId, new BigDecimal("1000"), null, null);
        createIncome(token, account1, systemCategoryId, new BigDecimal("2000"), null, null);
        createIncome(token, account2, systemCategoryId, new BigDecimal("3000"), null, null);

        TransactionFilterRequest req = new TransactionFilterRequest();
        req.setAccountId(account1);

        mockMvc.perform(post("/api/incomes/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].accountId").value(account1))
                .andExpect(jsonPath("$.content[1].accountId").value(account1));
    }

    @Test
    void postFilter_byDateRange_returnsIncomesInRange() throws Exception {
        String token   = registerAndGetToken("pf_inc_date");
        Long accountId = createAccount(token, "Счёт");
        createIncome(token, accountId, systemCategoryId, new BigDecimal("1000"), null,
                LocalDateTime.of(2024, 5, 1, 10, 0));
        createIncome(token, accountId, systemCategoryId, new BigDecimal("2000"), null,
                LocalDateTime.of(2024, 5, 15, 10, 0));
        createIncome(token, accountId, systemCategoryId, new BigDecimal("3000"), null,
                LocalDateTime.of(2024, 6, 1, 10, 0)); // за пределами

        TransactionFilterRequest req = new TransactionFilterRequest();
        req.setDateFrom(LocalDate.of(2024, 5, 1));
        req.setDateTo(LocalDate.of(2024, 5, 31));

        mockMvc.perform(post("/api/incomes/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void postFilter_byAccountAndDate_combinesFilters() throws Exception {
        String token    = registerAndGetToken("pf_inc_combo");
        Long account1   = createAccount(token, "Счёт 1");
        Long account2   = createAccount(token, "Счёт 2");
        createIncome(token, account1, systemCategoryId, new BigDecimal("1000"), null,
                LocalDateTime.of(2024, 3, 10, 12, 0)); // совпадает
        createIncome(token, account2, systemCategoryId, new BigDecimal("2000"), null,
                LocalDateTime.of(2024, 3, 10, 12, 0)); // не тот счёт
        createIncome(token, account1, systemCategoryId, new BigDecimal("3000"), null,
                LocalDateTime.of(2024, 4, 1, 12, 0));  // не та дата

        TransactionFilterRequest req = new TransactionFilterRequest();
        req.setAccountId(account1);
        req.setDateFrom(LocalDate.of(2024, 3, 1));
        req.setDateTo(LocalDate.of(2024, 3, 31));

        mockMvc.perform(post("/api/incomes/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].accountId").value(account1));
    }

    @Test
    void postFilter_byCategoryIds_returnsOnlyThoseCategories() throws Exception {
        String token   = registerAndGetToken("pf_inc_cat");
        Long accountId = createAccount(token, "Счёт");
        Long catA      = createUserCategory(token, "ПостФильтрА");
        Long catB      = createUserCategory(token, "ПостФильтрБ");

        createIncome(token, accountId, catA,            new BigDecimal("1000"), null, null);
        createIncome(token, accountId, catB,            new BigDecimal("2000"), null, null);
        createIncome(token, accountId, systemCategoryId, new BigDecimal("3000"), null, null);

        TransactionFilterRequest req = new TransactionFilterRequest();
        req.setCategoryIds(List.of(catA, catB));

        mockMvc.perform(post("/api/incomes/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void postFilter_doesNotReturnOtherUsersIncomes() throws Exception {
        String token1   = registerAndGetToken("pf_inc_iso1");
        String token2   = registerAndGetToken("pf_inc_iso2");
        Long accountId1 = createAccount(token1, "Счёт");
        createIncome(token1, accountId1, systemCategoryId, new BigDecimal("999"), null, null);

        TransactionFilterRequest req = new TransactionFilterRequest();

        mockMvc.perform(post("/api/incomes/filter")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    // ── недостающие тесты: авторизация update/delete ──────────────────────────

    @Test
    void update_withoutAuth_returnsUnauthorized() throws Exception {
        String token   = registerAndGetToken("upd_noauth1");
        Long accountId = createAccount(token, "Счёт");
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("200"));

        mockMvc.perform(put("/api/incomes/{id}", incomeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void delete_withoutAuth_returnsUnauthorized() throws Exception {
        String token   = registerAndGetToken("del_noauth1");
        Long accountId = createAccount(token, "Счёт");
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("50"), null, null);

        mockMvc.perform(delete("/api/incomes/{id}", incomeId))
                .andExpect(status().isUnauthorized());
    }

    // ── недостающие тесты: валидация update ───────────────────────────────────

    @Test
    void update_withZeroAmount_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("upd_zero1");
        Long accountId = createAccount(token, "Счёт");
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(BigDecimal.ZERO);

        mockMvc.perform(put("/api/incomes/{id}", incomeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_withNegativeAmount_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("upd_neg1");
        Long accountId = createAccount(token, "Счёт");
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("-50"));

        mockMvc.perform(put("/api/incomes/{id}", incomeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_withMissingAccountId_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("upd_noacc1");
        Long accountId = createAccount(token, "Счёт");
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        IncomeRequest req = new IncomeRequest();
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("100"));

        mockMvc.perform(put("/api/incomes/{id}", incomeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_withMissingCategoryId_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("upd_nocat1");
        Long accountId = createAccount(token, "Счёт");
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setAmount(new BigDecimal("100"));

        mockMvc.perform(put("/api/incomes/{id}", incomeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_nonExistentId_returnsNotFound() throws Exception {
        String token   = registerAndGetToken("upd_noexist1");
        Long accountId = createAccount(token, "Счёт");

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("100"));

        mockMvc.perform(put("/api/incomes/{id}", 999_999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void update_withWrongCategoryType_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("upd_wrongcat1");
        Long accountId = createAccount(token, "Счёт");
        Long incomeId  = createIncome(token, accountId, systemCategoryId, new BigDecimal("100"), null, null);

        Long expenseCategoryId = categoryRepository.findAll().stream()
                .filter(c -> c.isSystem() && c.getType() == ru.annnep.financial.financial.entity.CategoryType.EXPENSE)
                .findFirst()
                .orElseThrow()
                .getId();

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(expenseCategoryId);
        req.setAmount(new BigDecimal("100"));

        mockMvc.perform(put("/api/incomes/{id}", incomeId)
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

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("-100"));

        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_withMissingAccountId_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("crt_noacc1");

        IncomeRequest req = new IncomeRequest();
        req.setCategoryId(systemCategoryId);
        req.setAmount(new BigDecimal("100"));

        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_withWrongCategoryType_returnsBadRequest() throws Exception {
        String token   = registerAndGetToken("crt_wrongcat1");
        Long accountId = createAccount(token, "Счёт");

        Long expenseCategoryId = categoryRepository.findAll().stream()
                .filter(c -> c.isSystem() && c.getType() == ru.annnep.financial.financial.entity.CategoryType.EXPENSE)
                .findFirst()
                .orElseThrow()
                .getId();

        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(expenseCategoryId);
        req.setAmount(new BigDecimal("100"));

        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }
}
