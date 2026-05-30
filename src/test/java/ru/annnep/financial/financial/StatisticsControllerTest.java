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

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class StatisticsControllerTest {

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

    private Long createAccount(String token) throws Exception {
        AccountRequest req = new AccountRequest();
        req.setName("Счёт");
        req.setBalance(BigDecimal.ZERO);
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

    private void createExpense(String token, Long accountId, Long categoryId, BigDecimal amount) throws Exception {
        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(categoryId);
        req.setAmount(amount);
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    private void createIncome(String token, Long accountId, Long categoryId, BigDecimal amount) throws Exception {
        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(categoryId);
        req.setAmount(amount);
        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    // ── /expenses/by-category ─────────────────────────────────────────────────

    @Test
    void expensesByCategory_noExpenses_returnsEmptyList() throws Exception {
        String token = registerAndGetToken("stats_exp_empty");

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void expensesByCategory_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/statistics/expenses/by-category"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void expensesByCategory_singleCategory_returnsTotalSum() throws Exception {
        String token   = registerAndGetToken("stats_exp_single");
        Long accountId = createAccount(token);

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100.00"));
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("250.00"));
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("50.00"));

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].categoryId").value(systemExpenseCategoryId))
                .andExpect(jsonPath("$[0].categoryType").value("EXPENSE"))
                .andExpect(jsonPath("$[0].totalAmount").value(400.00));
    }

    @Test
    void expensesByCategory_multipleCategories_groupsCorrectly() throws Exception {
        String token   = registerAndGetToken("stats_exp_multi");
        Long accountId = createAccount(token);
        Long cat1 = createUserCategory(token, "Еда", CategoryType.EXPENSE);
        Long cat2 = createUserCategory(token, "Транспорт", CategoryType.EXPENSE);

        createExpense(token, accountId, cat1, new BigDecimal("500.00"));
        createExpense(token, accountId, cat1, new BigDecimal("300.00"));
        createExpense(token, accountId, cat2, new BigDecimal("200.00"));

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void expensesByCategory_sortedByTotalAmountDescending() throws Exception {
        String token   = registerAndGetToken("stats_exp_sort");
        Long accountId = createAccount(token);
        Long cat1 = createUserCategory(token, "Мелкое", CategoryType.EXPENSE);
        Long cat2 = createUserCategory(token, "Крупное", CategoryType.EXPENSE);

        createExpense(token, accountId, cat1, new BigDecimal("100.00"));
        createExpense(token, accountId, cat2, new BigDecimal("9000.00"));

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].totalAmount").value(9000.00))
                .andExpect(jsonPath("$[1].totalAmount").value(100.00));
    }

    @Test
    void expensesByCategory_doesNotReturnOtherUsersData() throws Exception {
        String token1   = registerAndGetToken("stats_exp_iso1");
        String token2   = registerAndGetToken("stats_exp_iso2");
        Long accountId1 = createAccount(token1);

        createExpense(token1, accountId1, systemExpenseCategoryId, new BigDecimal("999.00"));

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void expensesByCategory_responseContainsRequiredFields() throws Exception {
        String token   = registerAndGetToken("stats_exp_fields");
        Long accountId = createAccount(token);

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("300.00"));

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].categoryId").isNumber())
                .andExpect(jsonPath("$[0].categoryName").isNotEmpty())
                .andExpect(jsonPath("$[0].categoryColor").isNotEmpty())
                .andExpect(jsonPath("$[0].categoryType").value("EXPENSE"))
                .andExpect(jsonPath("$[0].totalAmount").isNumber())
                .andExpect(jsonPath("$[0].transactionCount").value(1));
    }

    @Test
    void expensesByCategory_categoryOverrideApplied() throws Exception {
        String token   = registerAndGetToken("stats_exp_override");
        Long accountId = createAccount(token);

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100.00"));

        CategoryRequest overrideReq = new CategoryRequest();
        overrideReq.setName("Мои расходы");
        overrideReq.setColor("#123456");
        overrideReq.setType(CategoryType.EXPENSE);
        mockMvc.perform(put("/api/categories/{id}", systemExpenseCategoryId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overrideReq))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].categoryName").value("Мои расходы"))
                .andExpect(jsonPath("$[0].categoryColor").value("#123456"));
    }

    // ── /incomes/by-category ──────────────────────────────────────────────────

    @Test
    void incomesByCategory_noIncomes_returnsEmptyList() throws Exception {
        String token = registerAndGetToken("stats_inc_empty");

        mockMvc.perform(get("/api/statistics/incomes/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void incomesByCategory_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/statistics/incomes/by-category"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void incomesByCategory_singleCategory_returnsTotalSum() throws Exception {
        String token   = registerAndGetToken("stats_inc_single");
        Long accountId = createAccount(token);

        createIncome(token, accountId, systemIncomeCategoryId, new BigDecimal("1000.00"));
        createIncome(token, accountId, systemIncomeCategoryId, new BigDecimal("2000.00"));

        mockMvc.perform(get("/api/statistics/incomes/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].categoryId").value(systemIncomeCategoryId))
                .andExpect(jsonPath("$[0].categoryType").value("INCOME"))
                .andExpect(jsonPath("$[0].totalAmount").value(3000.00));
    }

    @Test
    void incomesByCategory_multipleCategories_groupsCorrectly() throws Exception {
        String token   = registerAndGetToken("stats_inc_multi");
        Long accountId = createAccount(token);
        Long cat1 = createUserCategory(token, "Зарплата", CategoryType.INCOME);
        Long cat2 = createUserCategory(token, "Фриланс", CategoryType.INCOME);

        createIncome(token, accountId, cat1, new BigDecimal("50000.00"));
        createIncome(token, accountId, cat1, new BigDecimal("10000.00"));
        createIncome(token, accountId, cat2, new BigDecimal("15000.00"));

        mockMvc.perform(get("/api/statistics/incomes/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void incomesByCategory_sortedByTotalAmountDescending() throws Exception {
        String token   = registerAndGetToken("stats_inc_sort");
        Long accountId = createAccount(token);
        Long cat1 = createUserCategory(token, "Маленький доход", CategoryType.INCOME);
        Long cat2 = createUserCategory(token, "Большой доход", CategoryType.INCOME);

        createIncome(token, accountId, cat1, new BigDecimal("500.00"));
        createIncome(token, accountId, cat2, new BigDecimal("80000.00"));

        mockMvc.perform(get("/api/statistics/incomes/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].totalAmount").value(80000.00))
                .andExpect(jsonPath("$[1].totalAmount").value(500.00));
    }

    @Test
    void incomesByCategory_doesNotReturnOtherUsersData() throws Exception {
        String token1   = registerAndGetToken("stats_inc_iso1");
        String token2   = registerAndGetToken("stats_inc_iso2");
        Long accountId1 = createAccount(token1);

        createIncome(token1, accountId1, systemIncomeCategoryId, new BigDecimal("5000.00"));

        mockMvc.perform(get("/api/statistics/incomes/by-category")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void incomesByCategory_responseContainsRequiredFields() throws Exception {
        String token   = registerAndGetToken("stats_inc_fields");
        Long accountId = createAccount(token);

        createIncome(token, accountId, systemIncomeCategoryId, new BigDecimal("1000.00"));

        mockMvc.perform(get("/api/statistics/incomes/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].categoryId").isNumber())
                .andExpect(jsonPath("$[0].categoryName").isNotEmpty())
                .andExpect(jsonPath("$[0].categoryColor").isNotEmpty())
                .andExpect(jsonPath("$[0].categoryType").value("INCOME"))
                .andExpect(jsonPath("$[0].totalAmount").isNumber())
                .andExpect(jsonPath("$[0].transactionCount").value(1));
    }

    @Test
    void incomesByCategory_categoryOverrideApplied() throws Exception {
        String token   = registerAndGetToken("stats_inc_override");
        Long accountId = createAccount(token);

        createIncome(token, accountId, systemIncomeCategoryId, new BigDecimal("5000.00"));

        CategoryRequest overrideReq = new CategoryRequest();
        overrideReq.setName("Мои доходы");
        overrideReq.setColor("#ABCDEF");
        overrideReq.setType(CategoryType.INCOME);
        mockMvc.perform(put("/api/categories/{id}", systemIncomeCategoryId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(overrideReq))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/statistics/incomes/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].categoryName").value("Мои доходы"))
                .andExpect(jsonPath("$[0].categoryColor").value("#ABCDEF"));
    }

    // ── cross-type isolation ──────────────────────────────────────────────────

    @Test
    void expensesByCategory_doesNotIncludeIncomes() throws Exception {
        String token   = registerAndGetToken("stats_cross_exp");
        Long accountId = createAccount(token);

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100.00"));
        createIncome(token,  accountId, systemIncomeCategoryId,  new BigDecimal("500.00"));

        mockMvc.perform(get("/api/statistics/expenses/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].categoryType").value("EXPENSE"));
    }

    @Test
    void incomesByCategory_doesNotIncludeExpenses() throws Exception {
        String token   = registerAndGetToken("stats_cross_inc");
        Long accountId = createAccount(token);

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100.00"));
        createIncome(token,  accountId, systemIncomeCategoryId,  new BigDecimal("500.00"));

        mockMvc.perform(get("/api/statistics/incomes/by-category")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].categoryType").value("INCOME"));
    }
}
