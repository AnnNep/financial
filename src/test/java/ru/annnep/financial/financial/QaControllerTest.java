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
import ru.annnep.financial.financial.repository.*;

import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = "qa.enabled=true")
@Import(TestcontainersConfiguration.class)
class QaControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private ExpenseRepository expenseRepository;
    @Autowired private IncomeRepository incomeRepository;
    @Autowired private TransferRepository transferRepository;
    @Autowired private FriendshipRepository friendshipRepository;
    @Autowired private ContactRepository contactRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private NotificationSettingsRepository notificationSettingsRepository;
    @Autowired private UserAchievementRepository userAchievementRepository;
    @Autowired private UserStreakRepository streakRepository;
    @Autowired private CategoryRepository categoryRepository;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        notificationRepository.deleteAll();
        notificationSettingsRepository.deleteAll();
        transferRepository.deleteAll();
        expenseRepository.deleteAll();
        incomeRepository.deleteAll();
        userAchievementRepository.deleteAll();
        friendshipRepository.deleteAll();
        contactRepository.deleteAll();
        streakRepository.deleteAll();
        categoryRepository.findAll().stream().filter(c -> !c.isSystem()).forEach(categoryRepository::delete);
        accountRepository.deleteAll();
        userRepository.deleteAll();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private String registerAndGetToken(String username) throws Exception {
        String body = mockMvc.perform(post("/qa/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", username, "password", "Test1234"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("token").asText();
    }

    private Long getUserId(String username) throws Exception {
        String body = mockMvc.perform(post("/qa/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", username, "password", "Test1234"))))
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("userId").asLong();
    }

    // ── register ──────────────────────────────────────────────────────────────

    @Test
    void register_returnsTokenAndCredentials() throws Exception {
        mockMvc.perform(post("/qa/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", "alice", "password", "Pass1234"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").isNumber())
                .andExpect(jsonPath("$.username").value("alice"))
                .andExpect(jsonPath("$.password").value("Pass1234"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.email").value("alice@qa-test.com"))
                .andExpect(jsonPath("$.firstName").isNotEmpty())
                .andExpect(jsonPath("$.lastName").isNotEmpty());
    }

    @Test
    void registerRandom_returnsRandomCredentials() throws Exception {
        mockMvc.perform(post("/qa/register/random")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userId").isNumber())
                .andExpect(jsonPath("$.username").isNotEmpty())
                .andExpect(jsonPath("$.password").isNotEmpty())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.firstName").isNotEmpty())
                .andExpect(jsonPath("$.lastName").isNotEmpty());
    }

    @Test
    void registerRandomBatch_returnsNUsers() throws Exception {
        mockMvc.perform(post("/qa/register/random/batch")
                        .param("count", "3")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].userId").isNumber())
                .andExpect(jsonPath("$[1].userId").isNumber())
                .andExpect(jsonPath("$[2].userId").isNumber());
    }

    @Test
    void register_noAuthRequired() throws Exception {
        mockMvc.perform(post("/qa/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", "noauth", "password", "Pass1234"))))
                .andExpect(status().isOk());
    }

    // ── seed accounts ─────────────────────────────────────────────────────────

    @Test
    void seedAccounts_createsAccounts() throws Exception {
        String token = registerAndGetToken("bob");

        mockMvc.perform(post("/qa/seed/accounts")
                        .param("count", "3")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(3))
                .andExpect(jsonPath("$.accountIds", hasSize(3)));
    }

    // ── seed expenses ─────────────────────────────────────────────────────────

    @Test
    void seedExpenses_createsExpenses() throws Exception {
        String token = registerAndGetToken("carol");

        mockMvc.perform(post("/qa/seed/accounts")
                        .param("count", "1")
                        .header("Authorization", "Bearer " + token));

        mockMvc.perform(post("/qa/seed/expenses")
                        .param("count", "10")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(10));
    }

    @Test
    void seedExpenses_noAccounts_returnsZero() throws Exception {
        String token = registerAndGetToken("dave");

        mockMvc.perform(post("/qa/seed/expenses")
                        .param("count", "5")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(0));
    }

    // ── seed incomes ──────────────────────────────────────────────────────────

    @Test
    void seedIncomes_createsIncomes() throws Exception {
        String token = registerAndGetToken("eve");

        mockMvc.perform(post("/qa/seed/accounts")
                        .param("count", "1")
                        .header("Authorization", "Bearer " + token));

        mockMvc.perform(post("/qa/seed/incomes")
                        .param("count", "8")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(8));
    }

    // ── seed transfers ────────────────────────────────────────────────────────

    @Test
    void seedTransfers_createsTransfers() throws Exception {
        String token = registerAndGetToken("frank");

        mockMvc.perform(post("/qa/seed/accounts")
                        .param("count", "3")
                        .header("Authorization", "Bearer " + token));

        mockMvc.perform(post("/qa/seed/transfers")
                        .param("count", "4")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(4));
    }

    @Test
    void seedTransfers_oneAccount_returnsZero() throws Exception {
        String token = registerAndGetToken("grace");

        mockMvc.perform(post("/qa/seed/accounts")
                        .param("count", "1")
                        .header("Authorization", "Bearer " + token));

        mockMvc.perform(post("/qa/seed/transfers")
                        .param("count", "3")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(0));
    }

    // ── seed categories ───────────────────────────────────────────────────────

    @Test
    void seedCategories_createsCustomCategories() throws Exception {
        String token = registerAndGetToken("henry");

        mockMvc.perform(post("/qa/seed/categories")
                        .param("expenseCount", "2")
                        .param("incomeCount", "1")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(3))
                .andExpect(jsonPath("$.categoryIds", hasSize(3)));
    }

    // ── seed friends ──────────────────────────────────────────────────────────

    @Test
    void seedFriends_addsFriends() throws Exception {
        String token = registerAndGetToken("iris");
        Long jackId = getUserId("jack");
        Long kateId = getUserId("kate");

        mockMvc.perform(post("/qa/seed/friends")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("userIds", List.of(jackId, kateId))))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(2));
    }

    @Test
    void seedFriends_skipsSelf() throws Exception {
        String body = mockMvc.perform(post("/qa/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", "liam", "password", "Test1234"))))
                .andReturn().getResponse().getContentAsString();
        String token = objectMapper.readTree(body).get("token").asText();
        Long liamId = objectMapper.readTree(body).get("userId").asLong();

        mockMvc.perform(post("/qa/seed/friends")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("userIds", List.of(liamId))))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(0));
    }

    // ── seed contacts ─────────────────────────────────────────────────────────

    @Test
    void seedContacts_createsContacts() throws Exception {
        String token = registerAndGetToken("mia");

        mockMvc.perform(post("/qa/seed/contacts")
                        .param("count", "5")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(5));
    }

    // ── notifications ─────────────────────────────────────────────────────────

    @Test
    void sendNotification_createsAndReturns() throws Exception {
        String token = registerAndGetToken("noah");

        mockMvc.perform(post("/qa/notifications/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "type", "ACHIEVEMENT",
                                "title", "Тест!",
                                "body", "Проверка доставки",
                                "payload", "{\"achievementId\":1}")))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.type").value("ACHIEVEMENT"))
                .andExpect(jsonPath("$.title").value("Тест!"))
                .andExpect(jsonPath("$.read").value(false));
    }

    @Test
    void sendNotification_friendRequest() throws Exception {
        String token = registerAndGetToken("olivia");

        mockMvc.perform(post("/qa/notifications/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "type", "FRIEND_REQUEST",
                                "title", "Новый друг!",
                                "body", "Кто-то добавил вас",
                                "payload", "{\"friendId\":99}")))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("FRIEND_REQUEST"));
    }

    @Test
    void sendNotification_streakMilestone() throws Exception {
        String token = registerAndGetToken("peter");

        mockMvc.perform(post("/qa/notifications/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "type", "STREAK_MILESTONE",
                                "title", "Страйк: 30 дней!",
                                "body", "Поздравляем!",
                                "payload", "{\"streakDays\":30}")))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("STREAK_MILESTONE"));
    }

    @Test
    void seedNotifications_createsMultiple() throws Exception {
        String token = registerAndGetToken("quinn");

        mockMvc.perform(post("/qa/notifications/seed")
                        .param("count", "7")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.created").value(7));
    }

    @Test
    void sendNotification_visibleInNotificationsList() throws Exception {
        String token = registerAndGetToken("rose");
        notificationRepository.deleteAll();

        mockMvc.perform(post("/qa/notifications/send")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "type", "ACHIEVEMENT",
                                "title", "QA тест",
                                "body", "Видно в списке")))
                        .header("Authorization", "Bearer " + token));

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].title").value("QA тест"));
    }

    // ── streak ────────────────────────────────────────────────────────────────

    @Test
    void seedStreak_setsStreakDirectly() throws Exception {
        String token = registerAndGetToken("sam");

        mockMvc.perform(post("/qa/seed/streak")
                        .param("days", "30")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.activeDays").value(30));
    }

    // ── full scenario ─────────────────────────────────────────────────────────

    @Test
    void seedFull_createsEverything() throws Exception {
        mockMvc.perform(post("/qa/seed/full")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of(
                                "username", "fulltest",
                                "password", "FullPass1234"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username").value("fulltest"))
                .andExpect(jsonPath("$.user.password").value("FullPass1234"))
                .andExpect(jsonPath("$.user.token").isNotEmpty())
                .andExpect(jsonPath("$.accountIds", hasSize(3)))
                .andExpect(jsonPath("$.expensesCreated").value(30))
                .andExpect(jsonPath("$.incomesCreated").value(15))
                .andExpect(jsonPath("$.transfersCreated").value(5))
                .andExpect(jsonPath("$.customCategoryIds", hasSize(5)))
                .andExpect(jsonPath("$.contactsCreated").value(10))
                .andExpect(jsonPath("$.notificationsCreated").value(10))
                .andExpect(jsonPath("$.activeDays").value(14));
    }

    @Test
    void seedFull_withoutBody_generatesUsername() throws Exception {
        mockMvc.perform(post("/qa/seed/full")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.user.username", startsWith("qa_")))
                .andExpect(jsonPath("$.user.token").isNotEmpty());
    }

    @Test
    void seedFull_tokenWorksForRegularApi() throws Exception {
        String body = mockMvc.perform(post("/qa/seed/full")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andReturn().getResponse().getContentAsString();

        String token = objectMapper.readTree(body).get("user").get("token").asText();

        mockMvc.perform(get("/api/accounts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));
    }

    // ── cleanup ───────────────────────────────────────────────────────────────

    @Test
    void resetUserData_deletesDataKeepsUser() throws Exception {
        String body = mockMvc.perform(post("/qa/seed/full")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("username", "cleanup_test", "password", "Test1234"))))
                .andReturn().getResponse().getContentAsString();

        Long userId = objectMapper.readTree(body).get("user").get("userId").asLong();
        String token = objectMapper.readTree(body).get("user").get("token").asText();

        mockMvc.perform(delete("/qa/users/{userId}/data", userId))
                .andExpect(status().isNoContent());

        // User still exists and can authenticate
        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("cleanup_test"));

        // But data is gone
        mockMvc.perform(get("/api/accounts")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void resetAll_deletesEverything() throws Exception {
        mockMvc.perform(post("/qa/seed/full")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"));

        mockMvc.perform(delete("/qa/reset"))
                .andExpect(status().isNoContent());

        assert userRepository.count() == 0;
    }
}
