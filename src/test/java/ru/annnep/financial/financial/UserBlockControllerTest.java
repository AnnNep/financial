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
import ru.annnep.financial.financial.dto.LoginRequest;
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.entity.Role;
import ru.annnep.financial.financial.repository.*;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class UserBlockControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository        userRepository;
    @Autowired private TransferRepository    transferRepository;
    @Autowired private ExpenseRepository     expenseRepository;
    @Autowired private IncomeRepository      incomeRepository;
    @Autowired private AccountRepository     accountRepository;
    @Autowired private UserAchievementRepository userAchievementRepository;
    @Autowired private UserStreakRepository   userStreakRepository;
    @Autowired private FriendshipRepository  friendshipRepository;
    @Autowired private ContactRepository     contactRepository;
    @Autowired private UserAvatarRepository  avatarRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private NotificationSettingsRepository notificationSettingsRepository;
    @Autowired private UserCategoryOverrideRepository userCategoryOverrideRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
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
        userStreakRepository.deleteAll();
        userCategoryOverrideRepository.deleteAll();
        friendshipRepository.deleteAll();
        contactRepository.deleteAll();
        avatarRepository.deleteAll();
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

    /** Повышает пользователя до ADMIN напрямую через репозиторий. */
    private void grantAdmin(String username) {
        userRepository.findByUsername(username).ifPresent(u -> {
            u.setRole(Role.ADMIN);
            userRepository.save(u);
        });
    }

    private Long getUserId(String username) {
        return userRepository.findByUsername(username).orElseThrow().getId();
    }

    // ── disable / enable: happy path ─────────────────────────────────────────

    @Test
    void disable_byAdmin_returnsNoContent() throws Exception {
        String adminToken = registerAndGetToken("admin");
        grantAdmin("admin");

        registerAndGetToken("victim");
        Long victimId = getUserId("victim");

        mockMvc.perform(put("/api/users/{id}/disable", victimId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void enable_byAdmin_returnsNoContent() throws Exception {
        String adminToken = registerAndGetToken("admin2");
        grantAdmin("admin2");

        registerAndGetToken("victim2");
        Long victimId = getUserId("victim2");

        // сначала блокируем
        mockMvc.perform(put("/api/users/{id}/disable", victimId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // потом разблокируем
        mockMvc.perform(put("/api/users/{id}/enable", victimId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void disabledUser_cannotLogin() throws Exception {
        String adminToken = registerAndGetToken("admin3");
        grantAdmin("admin3");

        registerAndGetToken("blockeduser");
        Long victimId = getUserId("blockeduser");

        // Блокируем пользователя
        mockMvc.perform(put("/api/users/{id}/disable", victimId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // Пытаемся залогиниться — Spring Security должен отказать (disabled user)
        LoginRequest loginReq = new LoginRequest();
        loginReq.setUsername("blockeduser");
        loginReq.setPassword("password");

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void reenabled_user_canLoginAgain() throws Exception {
        String adminToken = registerAndGetToken("admin4");
        grantAdmin("admin4");

        registerAndGetToken("toggleuser");
        Long victimId = getUserId("toggleuser");

        // Блокируем
        mockMvc.perform(put("/api/users/{id}/disable", victimId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // Разблокируем
        mockMvc.perform(put("/api/users/{id}/enable", victimId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNoContent());

        // Теперь логин должен работать
        LoginRequest loginReq = new LoginRequest();
        loginReq.setUsername("toggleuser");
        loginReq.setPassword("password");

        mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk());
    }

    // ── security: non-admin ───────────────────────────────────────────────────

    @Test
    void disable_byNonAdmin_returnsForbidden() throws Exception {
        String userToken = registerAndGetToken("regular");
        registerAndGetToken("target");
        Long targetId = getUserId("target");

        mockMvc.perform(put("/api/users/{id}/disable", targetId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void enable_byNonAdmin_returnsForbidden() throws Exception {
        String userToken = registerAndGetToken("regular2");
        registerAndGetToken("target2");
        Long targetId = getUserId("target2");

        mockMvc.perform(put("/api/users/{id}/enable", targetId)
                        .header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void disable_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(put("/api/users/{id}/disable", 1L))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void enable_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(put("/api/users/{id}/enable", 1L))
                .andExpect(status().isUnauthorized());
    }

    // ── not found ────────────────────────────────────────────────────────────

    @Test
    void disable_nonExistentUser_returnsNotFound() throws Exception {
        String adminToken = registerAndGetToken("admin5");
        grantAdmin("admin5");

        mockMvc.perform(put("/api/users/{id}/disable", 999999L)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isNotFound());
    }
}
