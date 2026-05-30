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

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class StatisticsDateRangeTest {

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
        req.setBalance(BigDecimal.valueOf(100000));
        String body = mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private void createExpenseOnDate(String token, Long accountId, LocalDateTime date) throws Exception {
        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemExpenseCategoryId);
        req.setAmount(BigDecimal.valueOf(100));
        req.setDate(date);
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    private void createIncomeOnDate(String token, Long accountId, LocalDateTime date) throws Exception {
        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemIncomeCategoryId);
        req.setAmount(BigDecimal.valueOf(500));
        req.setDate(date);
        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    // ── GET /api/statistics/date-range ────────────────────────────────────────

    @Test
    void dateRange_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/statistics/date-range"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void dateRange_noTransactions_returnsNullDates() throws Exception {
        String token = registerAndGetToken("dr_empty");

        mockMvc.perform(get("/api/statistics/date-range")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstDate").isEmpty())
                .andExpect(jsonPath("$.lastDate").isEmpty());
    }

    @Test
    void dateRange_onlyExpenses_returnsCorrectRange() throws Exception {
        String token    = registerAndGetToken("dr_exp_only");
        Long accountId  = createAccount(token);

        createExpenseOnDate(token, accountId, LocalDateTime.of(2026, 1, 15, 10, 0));
        createExpenseOnDate(token, accountId, LocalDateTime.of(2026, 3, 20, 10, 0));
        createExpenseOnDate(token, accountId, LocalDateTime.of(2026, 2, 10, 10, 0));

        mockMvc.perform(get("/api/statistics/date-range")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstDate").value("2026-01-15"))
                .andExpect(jsonPath("$.lastDate").value("2026-03-20"));
    }

    @Test
    void dateRange_onlyIncomes_returnsCorrectRange() throws Exception {
        String token    = registerAndGetToken("dr_inc_only");
        Long accountId  = createAccount(token);

        createIncomeOnDate(token, accountId, LocalDateTime.of(2025, 6, 1, 9, 0));
        createIncomeOnDate(token, accountId, LocalDateTime.of(2026, 1, 31, 9, 0));

        mockMvc.perform(get("/api/statistics/date-range")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstDate").value("2025-06-01"))
                .andExpect(jsonPath("$.lastDate").value("2026-01-31"));
    }

    @Test
    void dateRange_expensesAndIncomes_takesOverallMinMax() throws Exception {
        String token    = registerAndGetToken("dr_both");
        Long accountId  = createAccount(token);

        // Самая ранняя — у дохода, самая поздняя — у расхода
        createIncomeOnDate( token, accountId, LocalDateTime.of(2025, 1, 1, 0, 0));
        createExpenseOnDate(token, accountId, LocalDateTime.of(2025, 6, 15, 0, 0));
        createExpenseOnDate(token, accountId, LocalDateTime.of(2026, 12, 31, 0, 0));
        createIncomeOnDate( token, accountId, LocalDateTime.of(2026, 3, 10, 0, 0));

        mockMvc.perform(get("/api/statistics/date-range")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstDate").value("2025-01-01"))
                .andExpect(jsonPath("$.lastDate").value("2026-12-31"));
    }

    @Test
    void dateRange_singleTransaction_firstEqualsLast() throws Exception {
        String token    = registerAndGetToken("dr_single");
        Long accountId  = createAccount(token);

        createExpenseOnDate(token, accountId, LocalDateTime.of(2026, 5, 20, 12, 0));

        mockMvc.perform(get("/api/statistics/date-range")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstDate").value("2026-05-20"))
                .andExpect(jsonPath("$.lastDate").value("2026-05-20"));
    }

    @Test
    void dateRange_doesNotReturnOtherUsersData() throws Exception {
        String token1   = registerAndGetToken("dr_iso1");
        String token2   = registerAndGetToken("dr_iso2");
        Long accountId1 = createAccount(token1);

        createExpenseOnDate(token1, accountId1, LocalDateTime.of(2024, 1, 1, 0, 0));

        mockMvc.perform(get("/api/statistics/date-range")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstDate").isEmpty())
                .andExpect(jsonPath("$.lastDate").isEmpty());
    }

    @Test
    void dateRange_withAccountId_filtersToThatAccount() throws Exception {
        String token = registerAndGetToken("dr_acct");

        // Создаём два счёта с разными датами транзакций
        AccountRequest req1 = new AccountRequest();
        req1.setName("Счёт А");
        req1.setBalance(BigDecimal.valueOf(100000));
        String body1 = mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req1))
                        .header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString();
        Long accountA = objectMapper.readTree(body1).get("id").asLong();

        AccountRequest req2 = new AccountRequest();
        req2.setName("Счёт Б");
        req2.setBalance(BigDecimal.valueOf(100000));
        String body2 = mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req2))
                        .header("Authorization", "Bearer " + token))
                .andReturn().getResponse().getContentAsString();
        Long accountB = objectMapper.readTree(body2).get("id").asLong();

        createExpenseOnDate(token, accountA, LocalDateTime.of(2025, 3, 1, 0, 0));
        createExpenseOnDate(token, accountA, LocalDateTime.of(2025, 9, 1, 0, 0));
        createExpenseOnDate(token, accountB, LocalDateTime.of(2024, 1, 1, 0, 0));
        createExpenseOnDate(token, accountB, LocalDateTime.of(2026, 12, 1, 0, 0));

        // Без фильтра — весь диапазон
        mockMvc.perform(get("/api/statistics/date-range")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstDate").value("2024-01-01"))
                .andExpect(jsonPath("$.lastDate").value("2026-12-01"));

        // Только счёт А
        mockMvc.perform(get("/api/statistics/date-range")
                        .param("accountId", accountA.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstDate").value("2025-03-01"))
                .andExpect(jsonPath("$.lastDate").value("2025-09-01"));
    }

    @Test
    void dateRange_withAccountId_noTransactions_returnsNullDates() throws Exception {
        String token   = registerAndGetToken("dr_acct_empty");
        Long accountId = createAccount(token);

        mockMvc.perform(get("/api/statistics/date-range")
                        .param("accountId", accountId.toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstDate").isEmpty())
                .andExpect(jsonPath("$.lastDate").isEmpty());
    }
}
