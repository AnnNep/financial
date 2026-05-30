package ru.annnep.financial.financial;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.junit.jupiter.api.Assertions;
import ru.annnep.financial.financial.dto.AccountRequest;
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.entity.Expense;
import ru.annnep.financial.financial.entity.Income;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.ExpenseRepository;
import ru.annnep.financial.financial.repository.IncomeRepository;
import ru.annnep.financial.financial.repository.UserRepository;

import java.math.BigDecimal;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AccountControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private IncomeRepository incomeRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        accountRepository.deleteAll();
        userRepository.deleteAll();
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

    private Long createAccountAndGetId(String token, String name, BigDecimal balance) throws Exception {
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

    // ── create ────────────────────────────────────────────────────────────────

    @Test
    void create_withNameAndBalance_returnsCreated() throws Exception {
        String token = registerAndGetToken("alice");

        AccountRequest req = new AccountRequest();
        req.setName("Основной счёт");
        req.setBalance(new BigDecimal("10000.00"));

        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Основной счёт"))
                .andExpect(jsonPath("$.balance").value(10000.00));
    }

    @Test
    void create_withoutBalance_defaultsToZero() throws Exception {
        String token = registerAndGetToken("bob");

        AccountRequest req = new AccountRequest();
        req.setName("Копилка");

        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.balance").value(0));
    }

    @Test
    void create_withBlankName_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("carol");

        AccountRequest req = new AccountRequest();
        req.setName("   ");
        req.setBalance(BigDecimal.ZERO);

        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_withoutAuth_returnsUnauthorized() throws Exception {
        AccountRequest req = new AccountRequest();
        req.setName("Счёт");

        mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    // ── list ──────────────────────────────────────────────────────────────────

    @Test
    void getAll_returnsOnlyOwnAccounts() throws Exception {
        String token1 = registerAndGetToken("dave");
        String token2 = registerAndGetToken("eve");

        createAccountAndGetId(token1, "Dave счёт 1", new BigDecimal("1000"));
        createAccountAndGetId(token1, "Dave счёт 2", new BigDecimal("2000"));
        createAccountAndGetId(token2, "Eve счёт", new BigDecimal("500"));

        // Dave sees only his 2 accounts
        mockMvc.perform(get("/api/accounts")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));

        // Eve sees only her 1 account
        mockMvc.perform(get("/api/accounts")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void getAll_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/accounts"))
                .andExpect(status().isUnauthorized());
    }

    // ── get by id ─────────────────────────────────────────────────────────────

    @Test
    void getById_ownAccount_returnsOk() throws Exception {
        String token = registerAndGetToken("frank");
        Long id = createAccountAndGetId(token, "Карта", new BigDecimal("5000"));

        mockMvc.perform(get("/api/accounts/{id}", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Карта"))
                .andExpect(jsonPath("$.balance").value(5000));
    }

    @Test
    void getById_anotherUsersAccount_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("grace");
        String token2 = registerAndGetToken("henry");
        Long id = createAccountAndGetId(token1, "Grace счёт", new BigDecimal("100"));

        // Henry cannot see Grace's account
        mockMvc.perform(get("/api/accounts/{id}", id)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    void getById_nonExistent_returnsNotFound() throws Exception {
        String token = registerAndGetToken("iris");

        mockMvc.perform(get("/api/accounts/{id}", 999999L)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    // ── rename ────────────────────────────────────────────────────────────────

    @Test
    void rename_validName_returnsUpdated() throws Exception {
        String token = registerAndGetToken("jack");
        Long id = createAccountAndGetId(token, "Старое название", BigDecimal.ZERO);

        mockMvc.perform(patch("/api/accounts/{id}/name", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Новое название")))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Новое название"));
    }

    @Test
    void rename_blankName_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("kate");
        Long id = createAccountAndGetId(token, "Счёт", BigDecimal.ZERO);

        mockMvc.perform(patch("/api/accounts/{id}/name", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "  ")))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rename_anotherUsersAccount_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("liam");
        String token2 = registerAndGetToken("mia");
        Long id = createAccountAndGetId(token1, "Liam счёт", BigDecimal.ZERO);

        mockMvc.perform(patch("/api/accounts/{id}/name", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", "Взломан")))
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    // ── set balance ───────────────────────────────────────────────────────────

    @Test
    void setBalance_positive_returnsUpdated() throws Exception {
        String token = registerAndGetToken("noah");
        Long id = createAccountAndGetId(token, "Счёт", BigDecimal.ZERO);

        mockMvc.perform(patch("/api/accounts/{id}/balance", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("balance", new BigDecimal("25000.50"))))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(25000.50));
    }

    @Test
    void setBalance_negative_allowedForCredit() throws Exception {
        String token = registerAndGetToken("olivia");
        Long id = createAccountAndGetId(token, "Кредитная карта", BigDecimal.ZERO);

        mockMvc.perform(patch("/api/accounts/{id}/balance", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("balance", new BigDecimal("-3000.00"))))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance").value(-3000.00));
    }

    @Test
    void setBalance_anotherUsersAccount_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("peter");
        String token2 = registerAndGetToken("quinn");
        Long id = createAccountAndGetId(token1, "Peter счёт", new BigDecimal("1000"));

        mockMvc.perform(patch("/api/accounts/{id}/balance", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("balance", BigDecimal.ZERO)))
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    // ── delete ────────────────────────────────────────────────────────────────

    @Test
    void delete_ownAccount_returnsNoContent() throws Exception {
        String token = registerAndGetToken("rose");
        Long id = createAccountAndGetId(token, "Удаляемый счёт", BigDecimal.ZERO);

        mockMvc.perform(delete("/api/accounts/{id}", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/accounts/{id}", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_anotherUsersAccount_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("sam");
        String token2 = registerAndGetToken("tina");
        Long id = createAccountAndGetId(token1, "Sam счёт", BigDecimal.ZERO);

        mockMvc.perform(delete("/api/accounts/{id}", id)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_nonExistent_returnsNotFound() throws Exception {
        String token = registerAndGetToken("uma");

        mockMvc.perform(delete("/api/accounts/{id}", 999999L)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_cascadesExpensesAndIncomes() throws Exception {
        String token = registerAndGetToken("cascade_user");
        Long accountId = createAccountAndGetId(token, "Счёт с тратами", new BigDecimal("10000"));

        var account = accountRepository.findById(accountId).orElseThrow();
        Category category = categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .findFirst()
                .orElseThrow();

        expenseRepository.save(Expense.builder()
                .account(account).category(category).amount(new BigDecimal("500")).build());
        incomeRepository.save(Income.builder()
                .account(account).category(category).amount(new BigDecimal("1000")).build());

        Assertions.assertEquals(1, expenseRepository.count());
        Assertions.assertEquals(1, incomeRepository.count());

        mockMvc.perform(delete("/api/accounts/{id}", accountId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        Assertions.assertEquals(0, expenseRepository.count());
        Assertions.assertEquals(0, incomeRepository.count());
    }

    // ── total balance ─────────────────────────────────────────────────────────

    @Test
    void getTotalBalance_multipleAccounts_returnsSum() throws Exception {
        String token = registerAndGetToken("victor");
        createAccountAndGetId(token, "Счёт 1", new BigDecimal("10000.00"));
        createAccountAndGetId(token, "Счёт 2", new BigDecimal("5000.50"));
        createAccountAndGetId(token, "Счёт 3", new BigDecimal("-2000.00"));

        mockMvc.perform(get("/api/accounts/total")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(13000.50));
    }

    @Test
    void getTotalBalance_noAccounts_returnsZero() throws Exception {
        String token = registerAndGetToken("wendy");

        mockMvc.perform(get("/api/accounts/total")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(0));
    }

    @Test
    void getTotalBalance_excludesOtherUsersAccounts() throws Exception {
        String token1 = registerAndGetToken("xander");
        String token2 = registerAndGetToken("yara");

        createAccountAndGetId(token1, "Xander счёт", new BigDecimal("50000.00"));
        createAccountAndGetId(token2, "Yara счёт", new BigDecimal("99999.00"));

        // Xander's total should not include Yara's account
        mockMvc.perform(get("/api/accounts/total")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").value(50000.00));
    }

    @Test
    void getTotalBalance_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/accounts/total"))
                .andExpect(status().isUnauthorized());
    }
}
