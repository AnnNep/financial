package ru.annnep.financial.financial;

import com.fasterxml.jackson.databind.ObjectMapper;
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
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.repository.*;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class AvatarControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private UserAvatarRepository avatarRepository;

    @Autowired
    private TransferRepository transferRepository;

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private IncomeRepository incomeRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private UserAchievementRepository userAchievementRepository;

    @Autowired
    private UserStreakRepository userStreakRepository;

    @Autowired
    private FriendshipRepository friendshipRepository;

    @Autowired
    private ContactRepository contactRepository;

    @Autowired
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationSettingsRepository notificationSettingsRepository;

    @Autowired
    private UserCategoryOverrideRepository userCategoryOverrideRepository;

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

    // ── helpers ──────────────────────────────────────────────────────────────

    private String registerAndGetToken(String username) throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setUsername(username);
        req.setEmail(username + "@example.com");
        req.setPassword("password");

        String body = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(body).get("token").asText();
    }

    private Long getUserId(String username) {
        return userRepository.findByUsername(username).orElseThrow().getId();
    }

    private MockMultipartFile jpegFile() {
        byte[] bytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3};
        return new MockMultipartFile("avatar", "photo.jpg", "image/jpeg", bytes);
    }

    private MockMultipartFile pngFile() {
        byte[] bytes = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 1, 2, 3};
        return new MockMultipartFile("avatar", "photo.png", "image/png", bytes);
    }

    // ── upload ────────────────────────────────────────────────────────────────

    @Test
    void upload_withValidJpeg_returnsOk() throws Exception {
        String token = registerAndGetToken("user1");
        Long userId = getUserId("user1");

        mockMvc.perform(multipart("/api/users/{id}/avatar", userId)
                        .file(jpegFile())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void upload_withValidPng_returnsOk() throws Exception {
        String token = registerAndGetToken("user2");
        Long userId = getUserId("user2");

        mockMvc.perform(multipart("/api/users/{id}/avatar", userId)
                        .file(pngFile())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void upload_withInvalidContentType_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("user3");
        Long userId = getUserId("user3");

        MockMultipartFile textFile = new MockMultipartFile(
                "avatar", "file.txt", "text/plain", "not an image".getBytes());

        mockMvc.perform(multipart("/api/users/{id}/avatar", userId)
                        .file(textFile)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void upload_withoutAuth_returnsUnauthorized() throws Exception {
        registerAndGetToken("user4");
        Long userId = getUserId("user4");

        mockMvc.perform(multipart("/api/users/{id}/avatar", userId)
                        .file(jpegFile()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void upload_forNonExistentUser_returnsNotFound() throws Exception {
        String token = registerAndGetToken("user5");

        mockMvc.perform(multipart("/api/users/{id}/avatar", 999999L)
                        .file(jpegFile())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    // ── get ───────────────────────────────────────────────────────────────────

    @Test
    void get_existingAvatar_returnsImageBytes() throws Exception {
        String token = registerAndGetToken("user6");
        Long userId = getUserId("user6");

        mockMvc.perform(multipart("/api/users/{id}/avatar", userId)
                .file(jpegFile())
                .header("Authorization", "Bearer " + token));

        mockMvc.perform(get("/api/users/{id}/avatar", userId))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(header().string("Content-Disposition", "inline; filename=\"photo.jpg\""));
    }

    @Test
    void get_avatarWithoutAuth_returnsOk() throws Exception {
        String token = registerAndGetToken("user7");
        Long userId = getUserId("user7");

        mockMvc.perform(multipart("/api/users/{id}/avatar", userId)
                .file(jpegFile())
                .header("Authorization", "Bearer " + token));

        // public endpoint — no auth needed
        mockMvc.perform(get("/api/users/{id}/avatar", userId))
                .andExpect(status().isOk());
    }

    @Test
    void get_missingAvatar_returnsNotFound() throws Exception {
        String token = registerAndGetToken("user8");
        Long userId = getUserId("user8");

        mockMvc.perform(get("/api/users/{id}/avatar", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    // ── update ────────────────────────────────────────────────────────────────

    @Test
    void upload_twice_replacesAvatar() throws Exception {
        String token = registerAndGetToken("user9");
        Long userId = getUserId("user9");

        mockMvc.perform(multipart("/api/users/{id}/avatar", userId)
                .file(jpegFile())
                .header("Authorization", "Bearer " + token));

        mockMvc.perform(multipart("/api/users/{id}/avatar", userId)
                        .file(pngFile())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/{id}/avatar", userId))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"));
    }

    // ── delete ────────────────────────────────────────────────────────────────

    @Test
    void delete_existingAvatar_returnsNoContent() throws Exception {
        String token = registerAndGetToken("user10");
        Long userId = getUserId("user10");

        mockMvc.perform(multipart("/api/users/{id}/avatar", userId)
                .file(jpegFile())
                .header("Authorization", "Bearer " + token));

        mockMvc.perform(delete("/api/users/{id}/avatar", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/users/{id}/avatar", userId))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_missingAvatar_returnsNotFound() throws Exception {
        String token = registerAndGetToken("user11");
        Long userId = getUserId("user11");

        mockMvc.perform(delete("/api/users/{id}/avatar", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_withoutAuth_returnsUnauthorized() throws Exception {
        registerAndGetToken("user12");
        Long userId = getUserId("user12");

        mockMvc.perform(delete("/api/users/{id}/avatar", userId))
                .andExpect(status().isUnauthorized());
    }

    // ── register with avatar ──────────────────────────────────────────────────

    @Test
    void registerWithAvatar_avatarStoredOnRegistration() throws Exception {
        MockMultipartFile avatar = jpegFile();

        String body = mockMvc.perform(multipart("/auth/register")
                        .file(avatar)
                        .param("username", "newuser")
                        .param("email", "newuser@example.com")
                        .param("password", "password123"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String token = objectMapper.readTree(body).get("token").asText();
        Long userId = getUserId("newuser");

        mockMvc.perform(get("/api/users/{id}/avatar", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"));
    }

    @Test
    void registerWithAvatar_withoutAvatar_noAvatarStored() throws Exception {
        String body = mockMvc.perform(multipart("/auth/register")
                        .param("username", "noavatar")
                        .param("email", "noavatar@example.com")
                        .param("password", "password123"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        String token = objectMapper.readTree(body).get("token").asText();
        Long userId = getUserId("noavatar");

        mockMvc.perform(get("/api/users/{id}/avatar", userId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }
}
