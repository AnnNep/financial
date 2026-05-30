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
import ru.annnep.financial.financial.entity.UserStreak;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.ExpenseRepository;
import ru.annnep.financial.financial.repository.IncomeRepository;
import ru.annnep.financial.financial.repository.UserAchievementRepository;
import ru.annnep.financial.financial.repository.UserRepository;
import ru.annnep.financial.financial.repository.UserStreakRepository;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class StreakControllerTest {

    @Autowired private WebApplicationContext     context;
    @Autowired private UserRepository            userRepository;
    @Autowired private AccountRepository         accountRepository;
    @Autowired private ExpenseRepository         expenseRepository;
    @Autowired private IncomeRepository          incomeRepository;
    @Autowired private CategoryRepository        categoryRepository;
    @Autowired private UserStreakRepository      streakRepository;
    @Autowired private UserAchievementRepository userAchievementRepository;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private MockMvc mockMvc;
    private Long    systemExpenseCategoryId;
    private Long    systemIncomeCategoryId;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        userAchievementRepository.deleteAll();
        streakRepository.deleteAll();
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
                .findFirst()
                .orElseThrow()
                .getId();
        systemIncomeCategoryId = categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .filter(c -> c.getType() == CategoryType.INCOME)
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

    private Long getUserId(String token) throws Exception {
        String body = mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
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

    private void createExpense(String token, Long accountId) throws Exception {
        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemExpenseCategoryId);
        req.setAmount(new BigDecimal("100"));
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    private void createIncome(String token, Long accountId) throws Exception {
        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemIncomeCategoryId);
        req.setAmount(new BigDecimal("100"));
        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    /** Сдвигает last_activity_date стрика назад на указанное кол-во дней */
    private void shiftLastActivity(Long userId, int daysBack) {
        UserStreak streak = streakRepository.findById(userId).orElseThrow();
        streak.setLastActivityDate(LocalDate.now().minusDays(daysBack));
        streakRepository.save(streak);
    }

    /** Устанавливает currentStreak напрямую в БД */
    private void setCurrentStreak(Long userId, int value) {
        UserStreak streak = streakRepository.findById(userId).orElseThrow();
        streak.setCurrentStreak(value);
        streakRepository.save(streak);
    }

    // ── streak GET ────────────────────────────────────────────────────────────

    @Test
    void getStreak_newUser_returnsZero() throws Exception {
        String token  = registerAndGetToken("u1");
        Long userId   = getUserId(token);

        mockMvc.perform(get("/api/users/{id}/streak", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(0))
                .andExpect(jsonPath("$.streakResetCount").value(0));
    }

    @Test
    void getStreak_afterExpense_streakIs1() throws Exception {
        String token  = registerAndGetToken("u2");
        Long userId   = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId);

        mockMvc.perform(get("/api/users/{id}/streak", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(1));
    }

    @Test
    void getStreak_afterIncome_streakIs1() throws Exception {
        String token  = registerAndGetToken("u3");
        Long userId   = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        createIncome(token, accountId);

        mockMvc.perform(get("/api/users/{id}/streak", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(1));
    }

    @Test
    void getStreak_multipleOperationsSameDay_streakStays1() throws Exception {
        String token  = registerAndGetToken("u4");
        Long userId   = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId);
        createExpense(token, accountId);
        createIncome(token, accountId);

        mockMvc.perform(get("/api/users/{id}/streak", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(1));
    }

    @Test
    void getStreak_consecutiveDay_increments() throws Exception {
        String token   = registerAndGetToken("u5");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId);           // streak = 1, lastActivity = today
        shiftLastActivity(userId, 1);              // simulate: yesterday
        createExpense(token, accountId);           // streak = 2

        mockMvc.perform(get("/api/users/{id}/streak", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(2));
    }

    @Test
    void getStreak_withinGracePeriod_continues() throws Exception {
        // Пропуск 3 дней — страйк не сгорает
        String token   = registerAndGetToken("u6");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId);           // streak = 1
        shiftLastActivity(userId, 3);              // 3 дня назад — в пределах grace (> 3 не выполняется)
        createExpense(token, accountId);           // streak = 2

        mockMvc.perform(get("/api/users/{id}/streak", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(2))
                .andExpect(jsonPath("$.streakResetCount").value(0));
    }

    @Test
    void getStreak_afterGracePeriodExpired_resetsStreak() throws Exception {
        // Пропуск 4 дней — страйк сгорает
        String token   = registerAndGetToken("u7");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId);           // streak = 1
        setCurrentStreak(userId, 10);              // допустим уже был 10
        shiftLastActivity(userId, 4);              // 4 дня назад — grace period истёк
        createExpense(token, accountId);           // streak сгорает → 1, resetCount = 1

        mockMvc.perform(get("/api/users/{id}/streak", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(1))
                .andExpect(jsonPath("$.streakResetCount").value(1));
    }

    @Test
    void getStreak_resetCountIncrements() throws Exception {
        String token   = registerAndGetToken("u8");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        // Сжигаем страйк 3 раза
        for (int i = 0; i < 3; i++) {
            createExpense(token, accountId);
            shiftLastActivity(userId, 4);
        }
        createExpense(token, accountId); // 3-й сброс

        mockMvc.perform(get("/api/users/{id}/streak", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.streakResetCount").value(3));
    }

    @Test
    void getStreak_otherUser_isVisible() throws Exception {
        String token1  = registerAndGetToken("u9");
        String token2  = registerAndGetToken("u10");
        Long user1Id   = getUserId(token1);
        Long accountId = createAccount(token1, "Счёт");

        createExpense(token1, accountId);  // user1 streak = 1

        // user2 видит страйк user1
        mockMvc.perform(get("/api/users/{id}/streak", user1Id)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(1));
    }

    @Test
    void getStreak_nonExistentUser_returns404() throws Exception {
        String token = registerAndGetToken("u11");

        mockMvc.perform(get("/api/users/999999/streak")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void getStreak_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/users/1/streak"))
                .andExpect(status().isUnauthorized());
    }

    // ── streak achievements ───────────────────────────────────────────────────

    @Test
    void achievement_30days_grantedWhenStreakReaches30() throws Exception {
        String token   = registerAndGetToken("s30");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId);       // streak = 1
        setCurrentStreak(userId, 29);          // симулируем 29 дней
        shiftLastActivity(userId, 1);          // вчера
        createExpense(token, accountId);       // streak = 30 → достижение

        mockMvc.perform(get("/api/users/{id}/achievements", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == '30 дней в строю')]").exists());
    }

    @Test
    void achievement_60days_grantedWhenStreakReaches60() throws Exception {
        String token   = registerAndGetToken("s60");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId);
        setCurrentStreak(userId, 59);
        shiftLastActivity(userId, 1);
        createIncome(token, accountId);        // streak = 60

        mockMvc.perform(get("/api/users/{id}/achievements", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == '60 дней в строю')]").exists());
    }

    @Test
    void achievement_90days_grantedWhenStreakReaches90() throws Exception {
        String token   = registerAndGetToken("s90");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId);
        setCurrentStreak(userId, 89);
        shiftLastActivity(userId, 1);
        createExpense(token, accountId);       // streak = 90

        mockMvc.perform(get("/api/users/{id}/achievements", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == '90 дней в строю')]").exists());
    }

    @Test
    void achievement_restlessI_grantedAfter5Resets() throws Exception {
        String token   = registerAndGetToken("restless1");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        for (int i = 0; i < 5; i++) {
            createExpense(token, accountId);
            shiftLastActivity(userId, 4);      // сбрасываем страйк
        }
        createExpense(token, accountId);       // 5-й сброс + новый страйк

        mockMvc.perform(get("/api/users/{id}/achievements", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Неугомонный I')]").exists());
    }

    @Test
    void achievement_restlessII_grantedAfter10Resets() throws Exception {
        String token   = registerAndGetToken("restless2");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        for (int i = 0; i < 10; i++) {
            createExpense(token, accountId);
            shiftLastActivity(userId, 4);
        }
        createExpense(token, accountId);

        mockMvc.perform(get("/api/users/{id}/achievements", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Неугомонный II')]").exists());
    }

    @Test
    void achievement_restlessIII_grantedAfter15Resets() throws Exception {
        String token   = registerAndGetToken("restless3");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        for (int i = 0; i < 15; i++) {
            createExpense(token, accountId);
            shiftLastActivity(userId, 4);
        }
        createExpense(token, accountId);

        mockMvc.perform(get("/api/users/{id}/achievements", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Неугомонный III')]").exists());
    }

    @Test
    void achievement_streakAchievements_notGrantedTwice() throws Exception {
        String token   = registerAndGetToken("idem");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId);
        setCurrentStreak(userId, 29);
        shiftLastActivity(userId, 1);
        createExpense(token, accountId);       // streak = 30, достижение выдаётся

        shiftLastActivity(userId, 1);
        createExpense(token, accountId);       // streak = 31, повторно не выдаётся

        mockMvc.perform(get("/api/users/{id}/achievements", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == '30 дней в строю')]", org.hamcrest.Matchers.hasSize(1)));
    }

    // ── streak counter logic ──────────────────────────────────────────────────

    @Test
    void streak_expenseAndIncome_bothCountForStreak() throws Exception {
        String token   = registerAndGetToken("mixed");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId);       // streak = 1
        shiftLastActivity(userId, 1);
        createIncome(token, accountId);        // streak = 2

        mockMvc.perform(get("/api/users/{id}/streak", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentStreak").value(2));
    }

    @Test
    void streak_resetCount_verifiedDirectlyInDb() throws Exception {
        String token   = registerAndGetToken("dbcheck");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId);
        shiftLastActivity(userId, 4);
        createExpense(token, accountId);       // reset #1

        UserStreak streak = streakRepository.findById(userId).orElseThrow();
        assertEquals(1, streak.getStreakResetCount());
        assertEquals(1, streak.getCurrentStreak());
    }
}
