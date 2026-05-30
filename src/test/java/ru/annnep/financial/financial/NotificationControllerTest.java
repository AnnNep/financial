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

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class NotificationControllerTest {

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
                .build());
    }

    private void clearNotifications() {
        notificationRepository.deleteAll();
    }

    // ── list notifications ────────────────────────────────────────────────────

    @Test
    void getNotifications_returnsPagedResult() throws Exception {
        String token = registerAndGetToken("alice");
        User alice = getUser("alice");
        clearNotifications();

        createNotification(alice, NotificationType.ACHIEVEMENT, "Title 1", "Body 1");
        createNotification(alice, NotificationType.FRIEND_REQUEST, "Title 2", "Body 2");
        createNotification(alice, NotificationType.STREAK_MILESTONE, "Title 3", "Body 3");

        mockMvc.perform(get("/api/notifications")
                        .param("page", "0")
                        .param("size", "2")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    void getNotifications_filterBySince() throws Exception {
        String token = registerAndGetToken("bob");
        User bob = getUser("bob");
        clearNotifications();

        // Record the time before creating notifications
        java.time.LocalDateTime beforeSecond = java.time.LocalDateTime.now();

        createNotification(bob, NotificationType.ACHIEVEMENT, "First", "Body 1");
        createNotification(bob, NotificationType.ACHIEVEMENT, "Second", "Body 2");

        // Using since = before creation should return all notifications
        mockMvc.perform(get("/api/notifications")
                        .param("since", beforeSecond.minusSeconds(1).toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)));

        // Using since = far future should return none
        mockMvc.perform(get("/api/notifications")
                        .param("since", java.time.LocalDateTime.now().plusDays(1).toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));
    }

    @Test
    void getNotifications_emptyForNewUser() throws Exception {
        String token = registerAndGetToken("carol");
        clearNotifications();

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void getNotifications_isolatedPerUser() throws Exception {
        String token1 = registerAndGetToken("dave");
        String token2 = registerAndGetToken("eve");
        User dave = getUser("dave");
        clearNotifications();

        createNotification(dave, NotificationType.ACHIEVEMENT, "Dave's notification", "Body");

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)));

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));
    }

    @Test
    void getNotifications_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/notifications"))
                .andExpect(status().isUnauthorized());
    }

    // ── unread count ──────────────────────────────────────────────────────────

    @Test
    void getUnreadCount_returnsCorrectCount() throws Exception {
        String token = registerAndGetToken("frank");
        User frank = getUser("frank");
        clearNotifications();

        createNotification(frank, NotificationType.ACHIEVEMENT, "T1", "B1");
        createNotification(frank, NotificationType.ACHIEVEMENT, "T2", "B2");
        Notification readNotification = createNotification(frank, NotificationType.ACHIEVEMENT, "T3", "B3");
        readNotification.setRead(true);
        notificationRepository.save(readNotification);

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(2));
    }

    @Test
    void getUnreadCount_zeroForNewUser() throws Exception {
        String token = registerAndGetToken("grace");
        clearNotifications();

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));
    }

    // ── mark as read ──────────────────────────────────────────────────────────

    @Test
    void markAsRead_setsReadTrue() throws Exception {
        String token = registerAndGetToken("henry");
        User henry = getUser("henry");
        clearNotifications();

        Notification n = createNotification(henry, NotificationType.ACHIEVEMENT, "Title", "Body");

        mockMvc.perform(put("/api/notifications/{id}/read", n.getId())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void markAsRead_otherUsersNotification_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("iris");
        String token2 = registerAndGetToken("jack");
        User iris = getUser("iris");
        clearNotifications();

        Notification n = createNotification(iris, NotificationType.ACHIEVEMENT, "Title", "Body");

        mockMvc.perform(put("/api/notifications/{id}/read", n.getId())
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    void markAsRead_nonExistent_returnsNotFound() throws Exception {
        String token = registerAndGetToken("kate");

        mockMvc.perform(put("/api/notifications/{id}/read", 999999L)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    // ── mark all as read ──────────────────────────────────────────────────────

    @Test
    void markAllAsRead_marksAllUnread() throws Exception {
        String token = registerAndGetToken("liam");
        User liam = getUser("liam");
        clearNotifications();

        createNotification(liam, NotificationType.ACHIEVEMENT, "T1", "B1");
        createNotification(liam, NotificationType.FRIEND_REQUEST, "T2", "B2");
        createNotification(liam, NotificationType.STREAK_MILESTONE, "T3", "B3");

        mockMvc.perform(put("/api/notifications/read-all")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(0));
    }

    @Test
    void markAllAsRead_doesNotAffectOtherUsers() throws Exception {
        String token1 = registerAndGetToken("mia");
        String token2 = registerAndGetToken("noah");
        User mia = getUser("mia");
        User noah = getUser("noah");
        clearNotifications();

        createNotification(mia, NotificationType.ACHIEVEMENT, "Mia's", "Body");
        createNotification(noah, NotificationType.ACHIEVEMENT, "Noah's", "Body");

        mockMvc.perform(put("/api/notifications/read-all")
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/notifications/unread-count")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.count").value(1));
    }

    // ── SSE stream ────────────────────────────────────────────────────────────

    @Test
    void sseStream_returnsOkWithCorrectContentType() throws Exception {
        String token = registerAndGetToken("olivia");

        mockMvc.perform(get("/api/notifications/stream")
                        .header("Authorization", "Bearer " + token)
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isOk());
    }

    @Test
    void sseStream_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/notifications/stream")
                        .accept(MediaType.TEXT_EVENT_STREAM))
                .andExpect(status().isUnauthorized());
    }

    // ── notification response structure ───────────────────────────────────────

    @Test
    void getNotifications_returnsCorrectStructure() throws Exception {
        String token = registerAndGetToken("peter");
        User peter = getUser("peter");
        clearNotifications();

        Notification n = notificationRepository.save(Notification.builder()
                .user(peter)
                .type(NotificationType.ACHIEVEMENT)
                .title("Новое достижение!")
                .body("Вы получили: Первый шаг")
                .payload("{\"achievementId\":1}")
                .read(false)
                .build());

        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(n.getId()))
                .andExpect(jsonPath("$.content[0].type").value("ACHIEVEMENT"))
                .andExpect(jsonPath("$.content[0].title").value("Новое достижение!"))
                .andExpect(jsonPath("$.content[0].body").value("Вы получили: Первый шаг"))
                .andExpect(jsonPath("$.content[0].payload").isNotEmpty())
                .andExpect(jsonPath("$.content[0].read").value(false))
                .andExpect(jsonPath("$.content[0].createdAt").isNotEmpty());
    }
}
