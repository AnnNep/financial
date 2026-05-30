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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import ru.annnep.financial.financial.dto.AccountRequest;
import ru.annnep.financial.financial.dto.AchievementRequest;
import ru.annnep.financial.financial.dto.ExpenseRequest;
import ru.annnep.financial.financial.dto.IncomeRequest;
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.entity.Role;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.AchievementRepository;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.ExpenseRepository;
import ru.annnep.financial.financial.repository.IncomeRepository;
import ru.annnep.financial.financial.repository.UserAchievementRepository;
import ru.annnep.financial.financial.repository.UserRepository;

import java.math.BigDecimal;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AchievementControllerTest {

    @Autowired private WebApplicationContext     context;
    @Autowired private UserRepository            userRepository;
    @Autowired private AccountRepository         accountRepository;
    @Autowired private ExpenseRepository         expenseRepository;
    @Autowired private IncomeRepository          incomeRepository;
    @Autowired private CategoryRepository        categoryRepository;
    @Autowired private AchievementRepository     achievementRepository;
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

    private String makeAdminAndGetToken(String username) throws Exception {
        String token = registerAndGetToken(username);
        User user = userRepository.findByUsername(username).orElseThrow();
        user.setRole(Role.ADMIN);
        userRepository.save(user);
        return token;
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

    private Long getUserId(String token) throws Exception {
        String body = mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private Long createAchievement(String adminToken, String name, String description) throws Exception {
        AchievementRequest req = new AchievementRequest();
        req.setName(name);
        req.setDescription(description);
        String body = mockMvc.perform(post("/api/achievements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private void createExpense(String token, Long accountId, BigDecimal amount) throws Exception {
        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemExpenseCategoryId);
        req.setAmount(amount);
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    private void createIncome(String token, Long accountId, BigDecimal amount) throws Exception {
        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(systemIncomeCategoryId);
        req.setAmount(amount);
        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    // ── admin CRUD ────────────────────────────────────────────────────────────

    @Test
    void create_asAdmin_returnsCreated() throws Exception {
        String adminToken = makeAdminAndGetToken("admin1");

        AchievementRequest req = new AchievementRequest();
        req.setName("Тест достижение");
        req.setDescription("Описание");

        mockMvc.perform(post("/api/achievements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Тест достижение"))
                .andExpect(jsonPath("$.hasImage").value(false));
    }

    @Test
    void create_asUser_returnsForbidden() throws Exception {
        String userToken = registerAndGetToken("user1");

        AchievementRequest req = new AchievementRequest();
        req.setName("Нельзя");
        req.setDescription("Описание");

        mockMvc.perform(post("/api/achievements")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void update_asAdmin_returnsUpdated() throws Exception {
        String adminToken = makeAdminAndGetToken("admin2");
        Long id = createAchievement(adminToken, "Старое", "Описание");

        AchievementRequest req = new AchievementRequest();
        req.setName("Новое название");
        req.setDescription("Новое описание");

        mockMvc.perform(put("/api/achievements/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Новое название"));
    }

    @Test
    void delete_asAdmin_removesAchievement() throws Exception {
        String adminToken = makeAdminAndGetToken("admin3");
        Long id = createAchievement(adminToken, "Удалить меня", "Описание");

        mockMvc.perform(delete("/api/achievements/{id}", id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/achievements/{id}", id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_asUser_returnsForbidden() throws Exception {
        String adminToken = makeAdminAndGetToken("admin4");
        String userToken  = registerAndGetToken("user4");
        Long id = createAchievement(adminToken, "Защищённое", "Описание");

        mockMvc.perform(delete("/api/achievements/{id}", id)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    // ── image upload / get ────────────────────────────────────────────────────

    @Test
    void uploadAndGetImage_asAdmin_works() throws Exception {
        String adminToken = makeAdminAndGetToken("admin5");
        Long id = createAchievement(adminToken, "Иконка", "Описание");

        byte[] fakeImage = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}; // JPEG header
        MockMultipartFile file = new MockMultipartFile("image", "icon.jpg",
                MediaType.IMAGE_JPEG_VALUE, fakeImage);

        mockMvc.perform(multipart("/api/achievements/{id}/image", id)
                        .file(file)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/achievements/{id}/image", id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_JPEG_VALUE));

        // hasImage flag is now true
        mockMvc.perform(get("/api/achievements/{id}", id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasImage").value(true));
    }

    @Test
    void getImage_noImage_returnsNotFound() throws Exception {
        String adminToken = makeAdminAndGetToken("admin6");
        Long id = createAchievement(adminToken, "Без иконки", "Описание");

        mockMvc.perform(get("/api/achievements/{id}/image", id)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }

    // ── list achievements ─────────────────────────────────────────────────────

    @Test
    void getAll_returnsSystemAndCustomAchievements() throws Exception {
        String userToken = registerAndGetToken("user5");

        mockMvc.perform(get("/api/achievements")
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThanOrEqualTo(12))));
    }

    @Test
    void getAll_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/achievements"))
                .andExpect(status().isUnauthorized());
    }

    // ── admin grant / revoke ──────────────────────────────────────────────────

    @Test
    void grantToUser_asAdmin_works() throws Exception {
        String adminToken = makeAdminAndGetToken("admin7");
        String userToken  = registerAndGetToken("user7");
        Long userId       = getUserId(userToken);
        Long achId        = createAchievement(adminToken, "Ручное", "Выдано вручную");

        mockMvc.perform(post("/api/users/{userId}/achievements/{achId}", userId, achId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Ручное"));

        mockMvc.perform(get("/api/users/{userId}/achievements", userId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Ручное')]").exists());
    }

    @Test
    void grantToUser_asUser_returnsForbidden() throws Exception {
        String adminToken = makeAdminAndGetToken("admin8");
        String userToken  = registerAndGetToken("user8");
        Long userId       = getUserId(userToken);
        Long achId        = createAchievement(adminToken, "Нельзя выдать", "Описание");

        mockMvc.perform(post("/api/users/{userId}/achievements/{achId}", userId, achId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void grantToUser_twice_returnsConflict() throws Exception {
        String adminToken = makeAdminAndGetToken("admin9");
        String userToken  = registerAndGetToken("user9");
        Long userId       = getUserId(userToken);
        Long achId        = createAchievement(adminToken, "Только раз", "Описание");

        mockMvc.perform(post("/api/users/{userId}/achievements/{achId}", userId, achId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/users/{userId}/achievements/{achId}", userId, achId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isConflict());
    }

    @Test
    void revokeFromUser_asAdmin_works() throws Exception {
        String adminToken = makeAdminAndGetToken("admin10");
        String userToken  = registerAndGetToken("user10");
        Long userId       = getUserId(userToken);
        Long achId        = createAchievement(adminToken, "Отозвать", "Описание");

        mockMvc.perform(post("/api/users/{userId}/achievements/{achId}", userId, achId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/users/{userId}/achievements/{achId}", userId, achId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/users/{userId}/achievements", userId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Отозвать')]").doesNotExist());
    }

    // ── view other user's achievements ────────────────────────────────────────

    @Test
    void getUserAchievements_otherUser_visible() throws Exception {
        String adminToken = makeAdminAndGetToken("admin11");
        String user1Token = registerAndGetToken("user11");
        String user2Token = registerAndGetToken("user12");
        Long user1Id      = getUserId(user1Token);
        Long achId        = createAchievement(adminToken, "Публичное", "Видно всем");

        mockMvc.perform(post("/api/users/{userId}/achievements/{achId}", user1Id, achId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isCreated());

        // user2 can see user1's achievements
        mockMvc.perform(get("/api/users/{userId}/achievements", user1Id)
                        .header("Authorization", "Bearer " + user2Token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Публичное')]").exists());
    }

    // ── auto-grant: registration ───────────────────────────────────────────────

    @Test
    void autoGrant_firstStep_onRegistration() throws Exception {
        String token  = registerAndGetToken("autoReg");
        Long userId   = getUserId(token);

        mockMvc.perform(get("/api/users/{userId}/achievements", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Первый шаг')]").exists());
    }

    // ── auto-grant: first expense ─────────────────────────────────────────────

    @Test
    void autoGrant_firstExpense_afterFirstExpenseCreated() throws Exception {
        String token   = registerAndGetToken("autoExp");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        createExpense(token, accountId, new BigDecimal("100"));

        mockMvc.perform(get("/api/users/{userId}/achievements", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Первый расход')]").exists());
    }

    // ── auto-grant: first income ──────────────────────────────────────────────

    @Test
    void autoGrant_firstIncome_afterFirstIncomeCreated() throws Exception {
        String token   = registerAndGetToken("autoInc");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт");

        createIncome(token, accountId, new BigDecimal("500"));

        mockMvc.perform(get("/api/users/{userId}/achievements", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Первый доход')]").exists());
    }

    // ── auto-grant: big spender ───────────────────────────────────────────────

    @Test
    void autoGrant_bigSpender_onExpenseOver10k() throws Exception {
        String token   = registerAndGetToken("bigSpend");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт", new BigDecimal("50000"));

        createExpense(token, accountId, new BigDecimal("15000"));

        mockMvc.perform(get("/api/users/{userId}/achievements", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Транжира')]").exists());
    }

    // ── auto-grant: millionaire ───────────────────────────────────────────────

    @Test
    void autoGrant_millionaire_whenBalanceExceeds1M() throws Exception {
        String token   = registerAndGetToken("millionaire");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт", new BigDecimal("900000"));

        createIncome(token, accountId, new BigDecimal("200000"));

        mockMvc.perform(get("/api/users/{userId}/achievements", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Миллионер')]").exists());
    }

    // ── auto-grant: idempotent (not granted twice) ────────────────────────────

    @Test
    void autoGrant_firstExpense_grantedOnlyOnce() throws Exception {
        String token   = registerAndGetToken("idempotent");
        Long userId    = getUserId(token);
        Long accountId = createAccount(token, "Счёт", new BigDecimal("10000"));

        createExpense(token, accountId, new BigDecimal("100"));
        createExpense(token, accountId, new BigDecimal("200"));
        createExpense(token, accountId, new BigDecimal("300"));

        mockMvc.perform(get("/api/users/{userId}/achievements", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Первый расход')]", hasSize(1)));
    }
}
