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
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.entity.Notification;
import ru.annnep.financial.financial.entity.NotificationType;
import ru.annnep.financial.financial.entity.User;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.NotificationRepository;
import ru.annnep.financial.financial.repository.NotificationSettingsRepository;
import ru.annnep.financial.financial.repository.TransferRepository;
import ru.annnep.financial.financial.repository.UserRepository;

import java.util.List;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Тесты на seen/read разделение уведомлений.
 *
 * seen — пользователь открыл экран уведомлений (бейдж сбрасывается).
 * read — пользователь просмотрел уведомление в viewport / кликнул на него.
 */
@SpringBootTest
@Import(TestcontainersConfiguration.class)
class NotificationSeenControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository userRepository;
    @Autowired private NotificationRepository notificationRepository;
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
        notificationRepository.deleteAll();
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

    private User getUser(String username) {
        return userRepository.findByUsername(username).orElseThrow();
    }

    private Notification createNotification(User user, NotificationType type, String title, String body) {
        return notificationRepository.save(Notification.builder()
                .user(user)
                .type(type)
                .title(title)
                .body(body)
                .read(false)
                .seen(false)
                .build());
    }

    private void clearNotifications() {
        notificationRepository.deleteAll();
    }

    // ── unseen count ──────────────────────────────────────────────────────────

    @Test
    void getUnseenCount_returnsCorrectCount() throws Exception {
        String token = registerAndGetToken("alice");
        User alice = getUser("alice");
        clearNotifications();

        createNotification(alice, NotificationType.ACHIEVEMENT, "T1", "B1");
        createNotification(alice, NotificationType.ACHIEVEMENT, "T2", "B2");
        Notification seenNotification = createNotification(alice, NotificationType.ACHIEVEMENT, "T3", "B3");
        seenNotification.setSeen(true);
        notificationRepository.save(seenNotification);

        mockMvc.perform(get("/api/notifications/unseen-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2));
    }

    @Test
    void getUnseenCount_zeroForNewUser() throws Exception {
        String token = registerAndGetToken("bob");
        clearNotifications();

        mockMvc.perform(get("/api/notifications/unseen-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void getUnseenCount_independentOfReadStatus() throws Exception {
        String token = registerAndGetToken("carol");
        User carol = getUser("carol");
        clearNotifications();

        // seen=false, read=true → всё ещё считается unseen для бейджа
        Notification n = createNotification(carol, NotificationType.ACHIEVEMENT, "T1", "B1");
        n.setRead(true);
        n.setSeen(false);
        notificationRepository.save(n);

        mockMvc.perform(get("/api/notifications/unseen-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));
    }

    @Test
    void getUnseenCount_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/notifications/unseen-count"))
                .andExpect(status().isUnauthorized());
    }

    // ── mark all as seen ──────────────────────────────────────────────────────

    @Test
    void markAllAsSeen_setsSeenTrueForAll() throws Exception {
        String token = registerAndGetToken("dave");
        User dave = getUser("dave");
        clearNotifications();

        createNotification(dave, NotificationType.ACHIEVEMENT, "T1", "B1");
        createNotification(dave, NotificationType.FRIEND_REQUEST, "T2", "B2");
        createNotification(dave, NotificationType.STREAK_MILESTONE, "T3", "B3");

        mockMvc.perform(put("/api/notifications/seen-all")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/notifications/unseen-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void markAllAsSeen_doesNotAffectReadStatus() throws Exception {
        String token = registerAndGetToken("eve");
        User eve = getUser("eve");
        clearNotifications();

        createNotification(eve, NotificationType.ACHIEVEMENT, "T1", "B1");
        createNotification(eve, NotificationType.ACHIEVEMENT, "T2", "B2");

        // Помечаем как seen
        mockMvc.perform(put("/api/notifications/seen-all")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // unread count всё ещё 2 — seen не влияет на read
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2));
    }

    @Test
    void markAllAsSeen_doesNotAffectOtherUsers() throws Exception {
        String token1 = registerAndGetToken("frank");
        String token2 = registerAndGetToken("grace");
        User frank = getUser("frank");
        User grace = getUser("grace");
        clearNotifications();

        createNotification(frank, NotificationType.ACHIEVEMENT, "Frank's", "Body");
        createNotification(grace, NotificationType.ACHIEVEMENT, "Grace's", "Body");

        mockMvc.perform(put("/api/notifications/seen-all")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isNoContent());

        // Frank: unseen = 0
        mockMvc.perform(get("/api/notifications/unseen-count")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));

        // Grace: unseen = 1 (не затронута)
        mockMvc.perform(get("/api/notifications/unseen-count")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));
    }

    @Test
    void markAllAsSeen_idempotent() throws Exception {
        String token = registerAndGetToken("henry");
        User henry = getUser("henry");
        clearNotifications();

        createNotification(henry, NotificationType.ACHIEVEMENT, "T1", "B1");

        mockMvc.perform(put("/api/notifications/seen-all")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Повторный вызов — не ломается
        mockMvc.perform(put("/api/notifications/seen-all")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/notifications/unseen-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));
    }

    // ── read batch (viewport) ─────────────────────────────────────────────────

    @Test
    void readBatch_marksSpecificNotificationsAsRead() throws Exception {
        String token = registerAndGetToken("iris");
        User iris = getUser("iris");
        clearNotifications();

        Notification n1 = createNotification(iris, NotificationType.ACHIEVEMENT, "T1", "B1");
        Notification n2 = createNotification(iris, NotificationType.FRIEND_REQUEST, "T2", "B2");
        Notification n3 = createNotification(iris, NotificationType.STREAK_MILESTONE, "T3", "B3");

        // Помечаем только n1 и n3
        List<Long> ids = List.of(n1.getId(), n3.getId());

        mockMvc.perform(put("/api/notifications/read-batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ids))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // unread count = 1 (только n2 осталась)
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));
    }

    @Test
    void readBatch_emptyList_noEffect() throws Exception {
        String token = registerAndGetToken("jack");
        User jack = getUser("jack");
        clearNotifications();

        createNotification(jack, NotificationType.ACHIEVEMENT, "T1", "B1");

        mockMvc.perform(put("/api/notifications/read-batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));
    }

    @Test
    void readBatch_doesNotAffectOtherUsersNotifications() throws Exception {
        String token1 = registerAndGetToken("kate");
        String token2 = registerAndGetToken("liam");
        User kate = getUser("kate");
        User liam = getUser("liam");
        clearNotifications();

        Notification kateN = createNotification(kate, NotificationType.ACHIEVEMENT, "Kate's", "Body");
        Notification liamN = createNotification(liam, NotificationType.ACHIEVEMENT, "Liam's", "Body");

        // Kate пытается пометить уведомление Liam'а
        mockMvc.perform(put("/api/notifications/read-batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(List.of(liamN.getId())))
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isNoContent());

        // Liam's notification всё ещё unread
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));
    }

    @Test
    void readBatch_idempotent() throws Exception {
        String token = registerAndGetToken("mia");
        User mia = getUser("mia");
        clearNotifications();

        Notification n = createNotification(mia, NotificationType.ACHIEVEMENT, "T1", "B1");

        List<Long> ids = List.of(n.getId());

        mockMvc.perform(put("/api/notifications/read-batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ids))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // Повторный вызов — не ломается
        mockMvc.perform(put("/api/notifications/read-batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(ids))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));
    }

    // ── seen field in response ────────────────────────────────────────────────

    @Test
    void getNotifications_includesSeenField() throws Exception {
        String token = registerAndGetToken("noah");
        User noah = getUser("noah");
        clearNotifications();

        Notification unseen = createNotification(noah, NotificationType.ACHIEVEMENT, "Unseen", "Body");
        Notification seen = createNotification(noah, NotificationType.ACHIEVEMENT, "Seen", "Body");
        seen.setSeen(true);
        notificationRepository.save(seen);

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.title == 'Seen')].seen").value(true))
                .andExpect(jsonPath("$.content[?(@.title == 'Unseen')].seen").value(false));
    }

    // ── combined scenario: seen + read are independent ────────────────────────

    @Test
    void seenAndRead_areIndependent() throws Exception {
        String token = registerAndGetToken("olivia");
        User olivia = getUser("olivia");
        clearNotifications();

        Notification n1 = createNotification(olivia, NotificationType.ACHIEVEMENT, "T1", "B1");
        Notification n2 = createNotification(olivia, NotificationType.ACHIEVEMENT, "T2", "B2");
        Notification n3 = createNotification(olivia, NotificationType.ACHIEVEMENT, "T3", "B3");

        // Шаг 1: unseen=3, unread=3
        mockMvc.perform(get("/api/notifications/unseen-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.count").value(3));
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.count").value(3));

        // Шаг 2: mark all seen → unseen=0, unread=3
        mockMvc.perform(put("/api/notifications/seen-all")
                        .header("Authorization", "Bearer " + token));

        mockMvc.perform(get("/api/notifications/unseen-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.count").value(0));
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.count").value(3));

        // Шаг 3: read batch n1, n2 → unseen=0, unread=1
        mockMvc.perform(put("/api/notifications/read-batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(List.of(n1.getId(), n2.getId())))
                        .header("Authorization", "Bearer " + token));

        mockMvc.perform(get("/api/notifications/unseen-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.count").value(0));
        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.count").value(1));
    }
}
