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
import ru.annnep.financial.financial.dto.NotificationSettingsRequest;
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.NotificationSettingsRepository;
import ru.annnep.financial.financial.repository.TransferRepository;
import ru.annnep.financial.financial.repository.UserRepository;

import java.time.LocalTime;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class NotificationSettingsControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private NotificationSettingsRepository notificationSettingsRepository;
    @Autowired private TransferRepository transferRepository;
    @Autowired private AccountRepository accountRepository;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        notificationSettingsRepository.deleteAll();
        transferRepository.deleteAll();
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

    // ── get settings ──────────────────────────────────────────────────────────

    @Test
    void getSettings_returnsDefaults() throws Exception {
        String token = registerAndGetToken("alice");

        mockMvc.perform(get("/api/notification-settings")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.reminderTime").value("20:00:00"))
                .andExpect(jsonPath("$.streakReminders").value(true))
                .andExpect(jsonPath("$.achievementNotifications").value(true))
                .andExpect(jsonPath("$.friendNotifications").value(true));
    }

    @Test
    void getSettings_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/notification-settings"))
                .andExpect(status().isUnauthorized());
    }

    // ── update settings ───────────────────────────────────────────────────────

    @Test
    void updateSettings_changesValues() throws Exception {
        String token = registerAndGetToken("bob");

        NotificationSettingsRequest req = new NotificationSettingsRequest();
        req.setEnabled(false);
        req.setReminderTime(LocalTime.of(9, 30));
        req.setStreakReminders(false);
        req.setAchievementNotifications(true);
        req.setFriendNotifications(false);

        mockMvc.perform(put("/api/notification-settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.reminderTime").value("09:30:00"))
                .andExpect(jsonPath("$.streakReminders").value(false))
                .andExpect(jsonPath("$.achievementNotifications").value(true))
                .andExpect(jsonPath("$.friendNotifications").value(false));
    }

    @Test
    void updateSettings_persistsChanges() throws Exception {
        String token = registerAndGetToken("carol");

        NotificationSettingsRequest req = new NotificationSettingsRequest();
        req.setEnabled(false);
        req.setReminderTime(LocalTime.of(8, 0));
        req.setStreakReminders(false);
        req.setAchievementNotifications(false);
        req.setFriendNotifications(false);

        mockMvc.perform(put("/api/notification-settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token));

        mockMvc.perform(get("/api/notification-settings")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false))
                .andExpect(jsonPath("$.reminderTime").value("08:00:00"))
                .andExpect(jsonPath("$.streakReminders").value(false))
                .andExpect(jsonPath("$.achievementNotifications").value(false))
                .andExpect(jsonPath("$.friendNotifications").value(false));
    }

    @Test
    void updateSettings_isolatedPerUser() throws Exception {
        String token1 = registerAndGetToken("dave");
        String token2 = registerAndGetToken("eve");

        NotificationSettingsRequest req = new NotificationSettingsRequest();
        req.setEnabled(false);
        req.setReminderTime(LocalTime.of(7, 0));
        req.setStreakReminders(false);
        req.setAchievementNotifications(false);
        req.setFriendNotifications(false);

        mockMvc.perform(put("/api/notification-settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token1));

        mockMvc.perform(get("/api/notification-settings")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.streakReminders").value(true));
    }

    @Test
    void updateSettings_withoutAuth_returnsUnauthorized() throws Exception {
        NotificationSettingsRequest req = new NotificationSettingsRequest();
        req.setEnabled(false);
        req.setReminderTime(LocalTime.of(9, 0));
        req.setStreakReminders(false);
        req.setAchievementNotifications(false);
        req.setFriendNotifications(false);

        mockMvc.perform(put("/api/notification-settings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }
}
