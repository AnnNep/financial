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
 * Тесты GET /api/expenses/by-category/{id} и GET /api/incomes/by-category/{id}:
 * фильтрация по accountId, amountFrom/amountTo, dateFrom/dateTo и пагинация.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ByCategoryFilterTest {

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

    // ── expenses by-category with accountId ──────────────────────────────────

    @Test
    void expenses_byCategory_filterByAccountId_returnsOnlyThatAccount() throws Exception {
        String token  = registerAndGetToken("bycat1");
        Long acc1     = createAccount(token, "Дебетовая", new BigDecimal("10000"));
        Long acc2     = createAccount(token, "Наличные",  new BigDecimal("10000"));

        createExpense(token, acc1, systemExpenseCategoryId, new BigDecimal("100"), null);
        createExpense(token, acc1, systemExpenseCategoryId, new BigDecimal("200"), null);
        createExpense(token, acc2, systemExpenseCategoryId, new BigDecimal("999"), null);

        mockMvc.perform(get("/api/expenses/by-category/{id}", systemExpenseCategoryId)
                        .param("accountId", acc1.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void expenses_byCategory_noAccountId_returnsAllAccounts() throws Exception {
        String token  = registerAndGetToken("bycat2");
        Long acc1     = createAccount(token, "Дебетовая", new BigDecimal("10000"));
        Long acc2     = createAccount(token, "Наличные",  new BigDecimal("10000"));

        createExpense(token, acc1, systemExpenseCategoryId, new BigDecimal("100"), null);
        createExpense(token, acc2, systemExpenseCategoryId, new BigDecimal("200"), null);

        mockMvc.perform(get("/api/expenses/by-category/{id}", systemExpenseCategoryId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void expenses_byCategory_filterByAmountRange() throws Exception {
        String token  = registerAndGetToken("bycat3");
        Long acc      = createAccount(token, "Счёт", new BigDecimal("10000"));

        createExpense(token, acc, systemExpenseCategoryId, new BigDecimal("50"),   null);
        createExpense(token, acc, systemExpenseCategoryId, new BigDecimal("500"),  null);
        createExpense(token, acc, systemExpenseCategoryId, new BigDecimal("5000"), null);

        mockMvc.perform(get("/api/expenses/by-category/{id}", systemExpenseCategoryId)
                        .param("amountFrom", "100")
                        .param("amountTo",   "1000")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].amount").value(500.0));
    }

    @Test
    void expenses_byCategory_filterByDateRange() throws Exception {
        String token  = registerAndGetToken("bycat4");
        Long acc      = createAccount(token, "Счёт", new BigDecimal("10000"));

        createExpense(token, acc, systemExpenseCategoryId, new BigDecimal("100"),
                LocalDateTime.of(2024, 1, 10, 0, 0));
        createExpense(token, acc, systemExpenseCategoryId, new BigDecimal("200"),
                LocalDateTime.of(2024, 5, 10, 0, 0));
        createExpense(token, acc, systemExpenseCategoryId, new BigDecimal("300"),
                LocalDateTime.of(2024, 9, 10, 0, 0));

        mockMvc.perform(get("/api/expenses/by-category/{id}", systemExpenseCategoryId)
                        .param("dateFrom", "2024-03-01")
                        .param("dateTo",   "2024-07-01")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void expenses_byCategory_filterByAccountIdAndDate_combined() throws Exception {
        String token  = registerAndGetToken("bycat5");
        Long acc1     = createAccount(token, "Дебетовая", new BigDecimal("10000"));
        Long acc2     = createAccount(token, "Наличные",  new BigDecimal("10000"));

        createExpense(token, acc1, systemExpenseCategoryId, new BigDecimal("100"),
                LocalDateTime.of(2024, 3, 1, 0, 0));
        createExpense(token, acc1, systemExpenseCategoryId, new BigDecimal("200"),
                LocalDateTime.of(2024, 9, 1, 0, 0));
        createExpense(token, acc2, systemExpenseCategoryId, new BigDecimal("999"),
                LocalDateTime.of(2024, 3, 15, 0, 0));

        mockMvc.perform(get("/api/expenses/by-category/{id}", systemExpenseCategoryId)
                        .param("accountId", acc1.toString())
                        .param("dateFrom",  "2024-01-01")
                        .param("dateTo",    "2024-06-30")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].amount").value(100.0));
    }

    @Test
    void expenses_byCategory_pagination_totalElementsIsCorrect() throws Exception {
        String token  = registerAndGetToken("bycat6");
        Long acc      = createAccount(token, "Счёт", new BigDecimal("100000"));

        for (int i = 1; i <= 7; i++) {
            createExpense(token, acc, systemExpenseCategoryId, new BigDecimal(i * 100), null);
        }

        mockMvc.perform(get("/api/expenses/by-category/{id}", systemExpenseCategoryId)
                        .param("page", "0")
                        .param("size", "3")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.totalElements").value(7))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    // ── incomes by-category with accountId ───────────────────────────────────

    @Test
    void incomes_byCategory_filterByAccountId_returnsOnlyThatAccount() throws Exception {
        String token  = registerAndGetToken("bycinc1");
        Long acc1     = createAccount(token, "Карта",   new BigDecimal("0"));
        Long acc2     = createAccount(token, "Копилка", new BigDecimal("0"));

        createIncome(token, acc1, systemIncomeCategoryId, new BigDecimal("10000"), null);
        createIncome(token, acc1, systemIncomeCategoryId, new BigDecimal("5000"),  null);
        createIncome(token, acc2, systemIncomeCategoryId, new BigDecimal("3000"),  null);

        mockMvc.perform(get("/api/incomes/by-category/{id}", systemIncomeCategoryId)
                        .param("accountId", acc2.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void incomes_byCategory_filterByAmountFrom() throws Exception {
        String token  = registerAndGetToken("bycinc2");
        Long acc      = createAccount(token, "Счёт", new BigDecimal("0"));

        createIncome(token, acc, systemIncomeCategoryId, new BigDecimal("500"),   null);
        createIncome(token, acc, systemIncomeCategoryId, new BigDecimal("5000"),  null);
        createIncome(token, acc, systemIncomeCategoryId, new BigDecimal("50000"), null);

        mockMvc.perform(get("/api/incomes/by-category/{id}", systemIncomeCategoryId)
                        .param("amountFrom", "1000")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }
}
