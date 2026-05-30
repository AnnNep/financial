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
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.ExpenseRepository;
import ru.annnep.financial.financial.repository.UserRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Тесты пагинации и SQL-уровневых фильтров для расходов.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class ExpensePaginationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository        userRepository;
    @Autowired private AccountRepository     accountRepository;
    @Autowired private ExpenseRepository     expenseRepository;
    @Autowired private CategoryRepository    categoryRepository;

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

        expenseRepository.deleteAll();
        categoryRepository.findAll().stream()
                .filter(c -> !c.isSystem())
                .forEach(categoryRepository::delete);
        accountRepository.deleteAll();
        userRepository.deleteAll();

        systemCategoryId = categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .filter(c -> c.getType() == CategoryType.EXPENSE)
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

    private Long createAccount(String token) throws Exception {
        AccountRequest req = new AccountRequest();
        req.setName("Счёт");
        req.setBalance(new BigDecimal("100000.00"));
        String body = mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private void createExpense(String token, Long accountId, BigDecimal amount, LocalDateTime date) throws Exception {
        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemCategoryId);
        req.setAmount(amount);
        req.setDate(date);
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    // ── pagination ────────────────────────────────────────────────────────────

    @Test
    void pagination_firstPage_returnsSizeAndTotalElements() throws Exception {
        String token     = registerAndGetToken("pager1");
        Long accountId   = createAccount(token);

        for (int i = 1; i <= 5; i++) {
            createExpense(token, accountId, new BigDecimal(i * 100), null);
        }

        mockMvc.perform(get("/api/expenses")
                        .param("page", "0")
                        .param("size", "3")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(3)))
                .andExpect(jsonPath("$.totalElements").value(5))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.number").value(0))
                .andExpect(jsonPath("$.size").value(3));
    }

    @Test
    void pagination_secondPage_returnsRemaining() throws Exception {
        String token   = registerAndGetToken("pager2");
        Long accountId = createAccount(token);

        for (int i = 1; i <= 5; i++) {
            createExpense(token, accountId, new BigDecimal(i * 100), null);
        }

        mockMvc.perform(get("/api/expenses")
                        .param("page", "1")
                        .param("size", "3")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.number").value(1));
    }

    @Test
    void pagination_defaultPageSize_returns20() throws Exception {
        String token   = registerAndGetToken("pager3");
        Long accountId = createAccount(token);

        // Создаём 25 расходов
        for (int i = 1; i <= 25; i++) {
            createExpense(token, accountId, new BigDecimal(i * 10), null);
        }

        mockMvc.perform(get("/api/expenses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(20)))
                .andExpect(jsonPath("$.totalElements").value(25));
    }

    // ── SQL date filter ───────────────────────────────────────────────────────

    @Test
    void filter_dateFrom_returnsOnlyExpensesAfterDate() throws Exception {
        String token   = registerAndGetToken("datefilter1");
        Long accountId = createAccount(token);

        LocalDateTime jan = LocalDateTime.of(2024, 1, 15, 10, 0);
        LocalDateTime mar = LocalDateTime.of(2024, 3, 10, 10, 0);
        LocalDateTime jun = LocalDateTime.of(2024, 6, 20, 10, 0);

        createExpense(token, accountId, new BigDecimal("100"), jan);
        createExpense(token, accountId, new BigDecimal("200"), mar);
        createExpense(token, accountId, new BigDecimal("300"), jun);

        mockMvc.perform(get("/api/expenses")
                        .param("dateFrom", "2024-03-01")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void filter_dateTo_returnsOnlyExpensesBeforeDate() throws Exception {
        String token   = registerAndGetToken("datefilter2");
        Long accountId = createAccount(token);

        LocalDateTime jan = LocalDateTime.of(2024, 1, 15, 10, 0);
        LocalDateTime mar = LocalDateTime.of(2024, 3, 10, 10, 0);
        LocalDateTime jun = LocalDateTime.of(2024, 6, 20, 10, 0);

        createExpense(token, accountId, new BigDecimal("100"), jan);
        createExpense(token, accountId, new BigDecimal("200"), mar);
        createExpense(token, accountId, new BigDecimal("300"), jun);

        mockMvc.perform(get("/api/expenses")
                        .param("dateTo", "2024-03-31")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_dateRange_returnsExpensesWithinRange() throws Exception {
        String token   = registerAndGetToken("datefilter3");
        Long accountId = createAccount(token);

        createExpense(token, accountId, new BigDecimal("100"), LocalDateTime.of(2024, 1, 5,  10, 0));
        createExpense(token, accountId, new BigDecimal("200"), LocalDateTime.of(2024, 3, 15, 10, 0));
        createExpense(token, accountId, new BigDecimal("300"), LocalDateTime.of(2024, 5, 25, 10, 0));
        createExpense(token, accountId, new BigDecimal("400"), LocalDateTime.of(2024, 8, 1,  10, 0));

        mockMvc.perform(get("/api/expenses")
                        .param("dateFrom", "2024-03-01")
                        .param("dateTo",   "2024-06-01")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_amountFrom_returnsOnlyExpensesAboveThreshold() throws Exception {
        String token   = registerAndGetToken("amtfilter1");
        Long accountId = createAccount(token);

        createExpense(token, accountId, new BigDecimal("50"),   null);
        createExpense(token, accountId, new BigDecimal("500"),  null);
        createExpense(token, accountId, new BigDecimal("1500"), null);

        mockMvc.perform(get("/api/expenses")
                        .param("amountFrom", "500")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_amountTo_returnsOnlyExpensesBelowThreshold() throws Exception {
        String token   = registerAndGetToken("amtfilter2");
        Long accountId = createAccount(token);

        createExpense(token, accountId, new BigDecimal("50"),   null);
        createExpense(token, accountId, new BigDecimal("500"),  null);
        createExpense(token, accountId, new BigDecimal("1500"), null);

        mockMvc.perform(get("/api/expenses")
                        .param("amountTo", "500")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_amountRange_returnsExpensesWithinRange() throws Exception {
        String token   = registerAndGetToken("amtfilter3");
        Long accountId = createAccount(token);

        createExpense(token, accountId, new BigDecimal("50"),   null);
        createExpense(token, accountId, new BigDecimal("300"),  null);
        createExpense(token, accountId, new BigDecimal("1000"), null);
        createExpense(token, accountId, new BigDecimal("5000"), null);

        mockMvc.perform(get("/api/expenses")
                        .param("amountFrom", "200")
                        .param("amountTo",   "2000")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_byAccountId_returnsOnlyThatAccountsExpenses() throws Exception {
        String token     = registerAndGetToken("accfilter1");
        Long account1    = createAccount(token);

        AccountRequest req2 = new AccountRequest();
        req2.setName("Второй");
        req2.setBalance(new BigDecimal("10000.00"));
        String body = mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        Long account2 = objectMapper.readTree(body).get("id").asLong();

        createExpense(token, account1, new BigDecimal("100"), null);
        createExpense(token, account1, new BigDecimal("200"), null);
        createExpense(token, account2, new BigDecimal("300"), null);

        mockMvc.perform(get("/api/expenses")
                        .param("accountId", account1.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));
    }

    @Test
    void filter_noFilters_returnsAllExpenses() throws Exception {
        String token   = registerAndGetToken("nofilter1");
        Long accountId = createAccount(token);

        createExpense(token, accountId, new BigDecimal("100"), null);
        createExpense(token, accountId, new BigDecimal("200"), null);
        createExpense(token, accountId, new BigDecimal("300"), null);

        mockMvc.perform(get("/api/expenses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void filter_noMatchingExpenses_returnsEmptyPage() throws Exception {
        String token   = registerAndGetToken("nofilter2");
        Long accountId = createAccount(token);

        createExpense(token, accountId, new BigDecimal("100"), LocalDateTime.of(2024, 1, 1, 10, 0));

        mockMvc.perform(get("/api/expenses")
                        .param("dateFrom", "2025-01-01")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }
}
