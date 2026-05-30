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
import ru.annnep.financial.financial.dto.AddFriendRequest;
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.entity.Account;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.entity.UserStreak;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.ExpenseRepository;
import ru.annnep.financial.financial.repository.FriendshipRepository;
import ru.annnep.financial.financial.repository.IncomeRepository;
import ru.annnep.financial.financial.repository.NotificationRepository;
import ru.annnep.financial.financial.repository.NotificationSettingsRepository;
import ru.annnep.financial.financial.repository.TransferRepository;
import ru.annnep.financial.financial.repository.UserAchievementRepository;
import ru.annnep.financial.financial.repository.UserRepository;
import ru.annnep.financial.financial.repository.UserStreakRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class NotificationIntegrationTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ExpenseRepository expenseRepository;
    @Autowired private IncomeRepository incomeRepository;
    @Autowired private FriendshipRepository friendshipRepository;
    @Autowired private UserAchievementRepository userAchievementRepository;
    @Autowired private UserStreakRepository streakRepository;
    @Autowired private TransferRepository transferRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private NotificationSettingsRepository notificationSettingsRepository;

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
        streakRepository.deleteAll();
        categoryRepository.findAll().stream()
                .filter(c -> !c.isSystem())
                .forEach(categoryRepository::delete);
        accountRepository.deleteAll();
        userRepository.deleteAll();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private String registerAndGetToken(String username) throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setUsername(username);
        req.setEmail(username + "@example.com");
        req.setPassword("password");
        req.setFirstName(username);
        req.setLastName("Test");

        String body = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(body).get("token").asText();
    }

    private User getUser(String username) {
        return userRepository.findByUsername(username).orElseThrow();
    }

    private Long createAccount(String token, String name) throws Exception {
        String body = mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("name", name, "balance", 100000)))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(body).get("id").asLong();
    }

    private Long getExpenseCategoryId() {
        return categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .filter(c -> c.getType() == CategoryType.EXPENSE)
                .findFirst()
                .orElseThrow()
                .getId();
    }

    private Long getIncomeCategoryId() {
        return categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .filter(c -> c.getType() == CategoryType.INCOME)
                .findFirst()
                .orElseThrow()
                .getId();
    }

    // ── achievement notification on registration ──────────────────────────────

    @Test
    void registration_grantsFirstStepAchievement_createsNotification() throws Exception {
        String token = registerAndGetToken("alice");

        // "Первый шаг" achievement is granted on registration
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].type").value("ACHIEVEMENT"))
                .andExpect(jsonPath("$.content[0].title").value("Новое достижение!"));
    }

    // ── achievement notification on first expense ─────────────────────────────

    @Test
    void firstExpense_createsAchievementNotification() throws Exception {
        String token = registerAndGetToken("bob");
        Long accountId = createAccount(token, "Main");
        Long categoryId = getExpenseCategoryId();

        Map<String, Object> expenseReq = Map.of(
                "accountId", accountId,
                "categoryId", categoryId,
                "amount", 500,
                "date", "2026-03-15T12:00:00"
        );

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(expenseReq))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());

        // Should have "Первый шаг" (registration) + "Первый расход" (first expense)
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    // ── friend notification ───────────────────────────────────────────────────

    @Test
    void addFriend_notifiesTheFriend() throws Exception {
        String aliceToken = registerAndGetToken("alice2");
        String bobToken = registerAndGetToken("bob2");
        User bob = getUser("bob2");

        AddFriendRequest req = new AddFriendRequest();
        req.setUserId(bob.getId());

        mockMvc.perform(post("/api/friends")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + aliceToken))
                .andExpect(status().isCreated());

        // Bob should receive a FRIEND_REQUEST notification
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.type == 'FRIEND_REQUEST')]").exists());
    }

    @Test
    void addFriend_notificationContainsFriendName() throws Exception {
        String aliceToken = registerAndGetToken("alice3");
        String bobToken = registerAndGetToken("bob3");
        User bob = getUser("bob3");

        AddFriendRequest req = new AddFriendRequest();
        req.setUserId(bob.getId());

        mockMvc.perform(post("/api/friends")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + aliceToken));

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + bobToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.type == 'FRIEND_REQUEST')].body")
                        .value(org.hamcrest.Matchers.hasItem(
                                org.hamcrest.Matchers.containsString("alice3"))));
    }

    // ── streak milestone notification ─────────────────────────────────────────

    @Test
    void streakMilestone_createsNotification() throws Exception {
        String token = registerAndGetToken("carol2");
        User carol = getUser("carol2");
        Long accountId = createAccount(token, "Main");
        Long categoryId = getExpenseCategoryId();

        // Manually set streak to 6 so next activity triggers milestone at 7
        streakRepository.save(UserStreak.builder()
                .userId(carol.getId())
                .currentStreak(6)
                .lastActivityDate(LocalDate.now().minusDays(1))
                .streakResetCount(0)
                .build());

        // Clear existing notifications from registration
        notificationRepository.deleteAll();

        Map<String, Object> expenseReq = Map.of(
                "accountId", accountId,
                "categoryId", categoryId,
                "amount", 100,
                "date", "2026-04-11T12:00:00"
        );

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(expenseReq))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());

        // Should have STREAK_MILESTONE notification
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.type == 'STREAK_MILESTONE')]").exists())
                .andExpect(jsonPath("$.content[?(@.type == 'STREAK_MILESTONE')].title")
                        .value(org.hamcrest.Matchers.hasItem("7 активных дней!")));
    }

    // ── notification settings respected ───────────────────────────────────────

    @Test
    void disabledAchievementNotifications_noNotificationCreated() throws Exception {
        String token = registerAndGetToken("dave2");

        // Clear notifications from registration
        notificationRepository.deleteAll();

        // Disable achievement notifications
        var settingsReq = Map.of(
                "enabled", true,
                "reminderTime", "20:00",
                "streakReminders", true,
                "achievementNotifications", false,
                "friendNotifications", true
        );
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/notification-settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(settingsReq))
                        .header("Authorization", "Bearer " + token));

        Long accountId = createAccount(token, "Main");
        Long categoryId = getExpenseCategoryId();

        Map<String, Object> expenseReq = Map.of(
                "accountId", accountId,
                "categoryId", categoryId,
                "amount", 500,
                "date", "2026-03-15T12:00:00"
        );

        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(expenseReq))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());

        // No achievement notifications should be created
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.type == 'ACHIEVEMENT')]").isEmpty());
    }

    @Test
    void disabledFriendNotifications_noNotificationCreated() throws Exception {
        registerAndGetToken("eve2");
        String frankToken = registerAndGetToken("frank2");
        User eve = getUser("eve2");

        // Clear notifications
        notificationRepository.deleteAll();

        // Eve disables friend notifications
        var settingsReq = Map.of(
                "enabled", true,
                "reminderTime", "20:00",
                "streakReminders", true,
                "achievementNotifications", true,
                "friendNotifications", false
        );
        String eveToken = registerAndGetToken("eve2_dummy");
        // Actually we need Eve's token — let's use login instead
        // Eve already registered, so let's set settings directly
        User eveUser = getUser("eve2");
        notificationSettingsRepository.save(
                ru.annnep.financial.financial.entity.NotificationSettings.builder()
                        .user(eveUser)
                        .enabled(true)
                        .reminderTime(java.time.LocalTime.of(20, 0))
                        .streakReminders(true)
                        .achievementNotifications(true)
                        .friendNotifications(false)
                        .build()
        );

        AddFriendRequest req = new AddFriendRequest();
        req.setUserId(eve.getId());

        mockMvc.perform(post("/api/friends")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + frankToken));

        // Eve should NOT have FRIEND_REQUEST notifications
        long friendNotificationCount = notificationRepository.findAll().stream()
                .filter(n -> n.getUser().getId().equals(eve.getId()))
                .filter(n -> n.getType() == ru.annnep.financial.financial.entity.NotificationType.FRIEND_REQUEST)
                .count();

        assert friendNotificationCount == 0 : "Expected 0 friend notifications but got " + friendNotificationCount;
    }
}
