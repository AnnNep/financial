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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CategoryTypeFilterTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository        userRepository;
    @Autowired private AccountRepository     accountRepository;
    @Autowired private CategoryRepository    categoryRepository;
    @Autowired private ExpenseRepository     expenseRepository;
    @Autowired private IncomeRepository      incomeRepository;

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

    private Long createAccount(String token, BigDecimal balance) throws Exception {
        AccountRequest req = new AccountRequest();
        req.setName("Счёт");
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

    // ── expenses: filter by categoryType ─────────────────────────────────────

    @Test
    void expenses_filterByExpenseType_returnsAllExpenses() throws Exception {
        String token   = registerAndGetToken("alice");
        Long accountId = createAccount(token, new BigDecimal("5000.00"));
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100.00"));
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("200.00"));

        mockMvc.perform(get("/api/expenses")
                        .param("categoryType", "EXPENSE")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void expenses_filterByIncomeType_returnsEmpty() throws Exception {
        String token   = registerAndGetToken("bob");
        Long accountId = createAccount(token, new BigDecimal("5000.00"));
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100.00"));

        mockMvc.perform(get("/api/expenses")
                        .param("categoryType", "INCOME")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void expenses_noFilter_returnsAll() throws Exception {
        String token   = registerAndGetToken("carol");
        Long accountId = createAccount(token, new BigDecimal("5000.00"));
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100.00"));
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("200.00"));
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("300.00"));

        mockMvc.perform(get("/api/expenses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)));
    }

    @Test
    void expenses_filterByExpenseType_withUserExpenseCategory_returnsExpenses() throws Exception {
        String token      = registerAndGetToken("dave");
        Long accountId    = createAccount(token, new BigDecimal("5000.00"));
        Long userExpCatId = createUserCategory(token, "Моя еда", CategoryType.EXPENSE);

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100.00"));
        createExpense(token, accountId, userExpCatId,            new BigDecimal("200.00"));

        mockMvc.perform(get("/api/expenses")
                        .param("categoryType", "EXPENSE")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void expenses_filterCombined_categoryTypeAndCategoryId() throws Exception {
        String token      = registerAndGetToken("eve");
        Long accountId    = createAccount(token, new BigDecimal("5000.00"));
        Long userExpCatId = createUserCategory(token, "Транспорт пользователя", CategoryType.EXPENSE);

        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100.00"));
        createExpense(token, accountId, userExpCatId,            new BigDecimal("200.00"));
        createExpense(token, accountId, userExpCatId,            new BigDecimal("300.00"));

        mockMvc.perform(get("/api/expenses")
                        .param("categoryType", "EXPENSE")
                        .param("categoryId",   userExpCatId.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    // ── incomes: filter by categoryType ──────────────────────────────────────

    @Test
    void incomes_filterByIncomeType_returnsAllIncomes() throws Exception {
        String token   = registerAndGetToken("frank");
        Long accountId = createAccount(token, new BigDecimal("0.00"));
        createIncome(token, accountId, systemIncomeCategoryId, new BigDecimal("1000.00"));
        createIncome(token, accountId, systemIncomeCategoryId, new BigDecimal("2000.00"));

        mockMvc.perform(get("/api/incomes")
                        .param("categoryType", "INCOME")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void incomes_filterByExpenseType_returnsEmpty() throws Exception {
        String token   = registerAndGetToken("grace");
        Long accountId = createAccount(token, new BigDecimal("0.00"));
        createIncome(token, accountId, systemIncomeCategoryId, new BigDecimal("500.00"));

        mockMvc.perform(get("/api/incomes")
                        .param("categoryType", "EXPENSE")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void incomes_noFilter_returnsAll() throws Exception {
        String token   = registerAndGetToken("henry");
        Long accountId = createAccount(token, new BigDecimal("0.00"));
        createIncome(token, accountId, systemIncomeCategoryId, new BigDecimal("100.00"));
        createIncome(token, accountId, systemIncomeCategoryId, new BigDecimal("200.00"));

        mockMvc.perform(get("/api/incomes")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void incomes_filterByIncomeType_withUserIncomeCategory_returnsIncomes() throws Exception {
        String token       = registerAndGetToken("iris");
        Long accountId     = createAccount(token, new BigDecimal("0.00"));
        Long userIncCatId  = createUserCategory(token, "Аренда", CategoryType.INCOME);

        createIncome(token, accountId, systemIncomeCategoryId, new BigDecimal("1000.00"));
        createIncome(token, accountId, userIncCatId,           new BigDecimal("500.00"));

        mockMvc.perform(get("/api/incomes")
                        .param("categoryType", "INCOME")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void incomes_filterCombined_categoryTypeAndCategoryId() throws Exception {
        String token      = registerAndGetToken("jack");
        Long accountId    = createAccount(token, new BigDecimal("0.00"));
        Long userIncCatId = createUserCategory(token, "Подработка", CategoryType.INCOME);

        createIncome(token, accountId, systemIncomeCategoryId, new BigDecimal("1000.00"));
        createIncome(token, accountId, userIncCatId,           new BigDecimal("300.00"));
        createIncome(token, accountId, userIncCatId,           new BigDecimal("400.00"));

        mockMvc.perform(get("/api/incomes")
                        .param("categoryType", "INCOME")
                        .param("categoryId",   userIncCatId.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    // ── response contains categoryType field ─────────────────────────────────

    @Test
    void expenses_response_containsCategoryType() throws Exception {
        String token   = registerAndGetToken("kate");
        Long accountId = createAccount(token, new BigDecimal("5000.00"));
        createExpense(token, accountId, systemExpenseCategoryId, new BigDecimal("100.00"));

        mockMvc.perform(get("/api/expenses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].categoryType").value("EXPENSE"));
    }

    @Test
    void incomes_response_containsCategoryType() throws Exception {
        String token   = registerAndGetToken("liam");
        Long accountId = createAccount(token, new BigDecimal("0.00"));
        createIncome(token, accountId, systemIncomeCategoryId, new BigDecimal("1000.00"));

        mockMvc.perform(get("/api/incomes")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].categoryType").value("INCOME"));
    }
}
