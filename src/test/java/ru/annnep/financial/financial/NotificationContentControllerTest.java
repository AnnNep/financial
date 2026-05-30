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
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.entity.UserStreak;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.TransferRepository;
import ru.annnep.financial.financial.repository.UserRepository;
import ru.annnep.financial.financial.repository.UserStreakRepository;

import java.time.LocalDate;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class NotificationContentControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private UserStreakRepository streakRepository;
    @Autowired private TransferRepository transferRepository;
    @Autowired private AccountRepository accountRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        transferRepository.deleteAll();
        streakRepository.deleteAll();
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

    // ── get content ───────────────────────────────────────────────────────────

    @Test
    void getContent_noStreak_returnsDefaultMessage() throws Exception {
        String token = registerAndGetToken("alice");

        mockMvc.perform(get("/api/notification-content")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Финансовый трекер"))
                .andExpect(jsonPath("$.body").value("Не забудьте записать свои расходы за сегодня!"));
    }

    @Test
    void getContent_withActiveStreak_returnsStreakMessage() throws Exception {
        String token = registerAndGetToken("bob");
        User bob = getUser("bob");

        streakRepository.save(UserStreak.builder()
                .userId(bob.getId())
                .currentStreak(14)
                .lastActivityDate(LocalDate.now())
                .streakResetCount(0)
                .build());

        mockMvc.perform(get("/api/notification-content")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Ваш страйк: 14 дней!"))
                .andExpect(jsonPath("$.body").value("Не забудьте записать расходы, чтобы не потерять страйк!"));
    }

    @Test
    void getContent_withZeroStreak_returnsStartNewStreakMessage() throws Exception {
        String token = registerAndGetToken("carol");
        User carol = getUser("carol");

        streakRepository.save(UserStreak.builder()
                .userId(carol.getId())
                .currentStreak(0)
                .lastActivityDate(LocalDate.now().minusDays(5))
                .streakResetCount(2)
                .build());

        mockMvc.perform(get("/api/notification-content")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Финансовый трекер"))
                .andExpect(jsonPath("$.body").value("Начните новый страйк — запишите расходы за сегодня!"));
    }

    @Test
    void getContent_streak1Day_correctPluralization() throws Exception {
        String token = registerAndGetToken("dave");
        User dave = getUser("dave");

        streakRepository.save(UserStreak.builder()
                .userId(dave.getId())
                .currentStreak(1)
                .lastActivityDate(LocalDate.now())
                .streakResetCount(0)
                .build());

        mockMvc.perform(get("/api/notification-content")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Ваш страйк: 1 день!"));
    }

    @Test
    void getContent_streak3Days_correctPluralization() throws Exception {
        String token = registerAndGetToken("eve");
        User eve = getUser("eve");

        streakRepository.save(UserStreak.builder()
                .userId(eve.getId())
                .currentStreak(3)
                .lastActivityDate(LocalDate.now())
                .streakResetCount(0)
                .build());

        mockMvc.perform(get("/api/notification-content")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Ваш страйк: 3 дня!"));
    }

    @Test
    void getContent_streak5Days_correctPluralization() throws Exception {
        String token = registerAndGetToken("frank");
        User frank = getUser("frank");

        streakRepository.save(UserStreak.builder()
                .userId(frank.getId())
                .currentStreak(5)
                .lastActivityDate(LocalDate.now())
                .streakResetCount(0)
                .build());

        mockMvc.perform(get("/api/notification-content")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Ваш страйк: 5 дней!"));
    }

    @Test
    void getContent_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/notification-content"))
                .andExpect(status().isUnauthorized());
    }
}
