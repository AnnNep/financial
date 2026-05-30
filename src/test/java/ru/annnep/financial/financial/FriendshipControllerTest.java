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
import ru.annnep.financial.financial.dto.AddFriendRequest;
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.repository.*;

import java.util.Map;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class FriendshipControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FriendshipRepository friendshipRepository;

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
    private NotificationRepository notificationRepository;

    @Autowired
    private NotificationSettingsRepository notificationSettingsRepository;

    @Autowired
    private UserCategoryOverrideRepository userCategoryOverrideRepository;

    @Autowired
    private ContactRepository contactRepository;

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

    private String registerAndGetToken(String username, String firstName, String lastName) throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setUsername(username);
        req.setEmail(username + "@example.com");
        req.setPassword("password");
        req.setFirstName(firstName);
        req.setLastName(lastName);

        String body = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(body).get("token").asText();
    }

    private Long getUserId(String username) {
        return userRepository.findByUsername(username).orElseThrow().getId();
    }

    private Long addFriendAndGetId(String ownerToken, Long friendUserId) throws Exception {
        AddFriendRequest req = new AddFriendRequest();
        req.setUserId(friendUserId);

        String body = mockMvc.perform(post("/api/friends")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(body).get("friendshipId").asLong();
    }

    // ── add friend ────────────────────────────────────────────────────────────

    @Test
    void addFriend_validRequest_returnsCreated() throws Exception {
        String token1 = registerAndGetToken("alice", "Alice", "Smith");
        registerAndGetToken("bob", "Bob", "Jones");
        Long bobId = getUserId("bob");

        AddFriendRequest req = new AddFriendRequest();
        req.setUserId(bobId);

        mockMvc.perform(post("/api/friends")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.friendshipId").isNumber())
                .andExpect(jsonPath("$.username").value("bob"))
                .andExpect(jsonPath("$.firstName").value("Bob"))
                .andExpect(jsonPath("$.lastName").value("Jones"))
                .andExpect(jsonPath("$.favorite").value(false));
    }

    @Test
    void addFriend_selfFriend_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("carol", "Carol", "White");
        Long carolId = getUserId("carol");

        AddFriendRequest req = new AddFriendRequest();
        req.setUserId(carolId);

        mockMvc.perform(post("/api/friends")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void addFriend_duplicate_returnsConflict() throws Exception {
        String token1 = registerAndGetToken("dave", "Dave", "Brown");
        registerAndGetToken("eve", "Eve", "Davis");
        Long eveId = getUserId("eve");

        AddFriendRequest req = new AddFriendRequest();
        req.setUserId(eveId);

        mockMvc.perform(post("/api/friends")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token1));

        mockMvc.perform(post("/api/friends")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isConflict());
    }

    @Test
    void addFriend_nonExistentUser_returnsNotFound() throws Exception {
        String token = registerAndGetToken("frank", "Frank", "Green");

        AddFriendRequest req = new AddFriendRequest();
        req.setUserId(999999L);

        mockMvc.perform(post("/api/friends")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void addFriend_withoutAuth_returnsUnauthorized() throws Exception {
        registerAndGetToken("grace", "Grace", "Hall");
        Long graceId = getUserId("grace");

        AddFriendRequest req = new AddFriendRequest();
        req.setUserId(graceId);

        mockMvc.perform(post("/api/friends")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    // ── list friends ──────────────────────────────────────────────────────────

    @Test
    void listFriends_returnsAll() throws Exception {
        String token = registerAndGetToken("henry", "Henry", "King");
        registerAndGetToken("iris", "Iris", "Lee");
        registerAndGetToken("jack", "Jack", "Moon");
        addFriendAndGetId(token, getUserId("iris"));
        addFriendAndGetId(token, getUserId("jack"));

        mockMvc.perform(get("/api/friends")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void listFriends_emptyForNewUser() throws Exception {
        String token = registerAndGetToken("quinn", "Quinn", "Troy");

        mockMvc.perform(get("/api/friends")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    // ── get by id ─────────────────────────────────────────────────────────────

    @Test
    void getFriendById_returnsOk() throws Exception {
        String token = registerAndGetToken("rose", "Rose", "Vega");
        registerAndGetToken("sam", "Sam", "Fox");
        Long friendshipId = addFriendAndGetId(token, getUserId("sam"));

        mockMvc.perform(get("/api/friends/{id}", friendshipId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("sam"));
    }

    @Test
    void getFriendById_wrongOwner_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("tina", "Tina", "Ray");
        String token2 = registerAndGetToken("uma", "Uma", "Cruz");
        registerAndGetToken("vic", "Vic", "Diaz");
        Long friendshipId = addFriendAndGetId(token1, getUserId("vic"));

        mockMvc.perform(get("/api/friends/{id}", friendshipId)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    // ── delete ────────────────────────────────────────────────────────────────

    @Test
    void deleteFriend_returnsNoContent() throws Exception {
        String token = registerAndGetToken("wendy", "Wendy", "Hart");
        registerAndGetToken("xander", "Xander", "Page");
        Long friendshipId = addFriendAndGetId(token, getUserId("xander"));

        mockMvc.perform(delete("/api/friends/{id}", friendshipId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/friends/{id}", friendshipId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void deleteFriend_notFound_returnsNotFound() throws Exception {
        String token = registerAndGetToken("yara", "Yara", "Cole");

        mockMvc.perform(delete("/api/friends/{id}", 999999L)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    // ── favorite ──────────────────────────────────────────────────────────────

    @Test
    void setFavorite_true_returnsFavoriteTrue() throws Exception {
        String token = registerAndGetToken("zach", "Zach", "Hunt");
        registerAndGetToken("anna", "Anna", "Reed");
        Long friendshipId = addFriendAndGetId(token, getUserId("anna"));

        mockMvc.perform(patch("/api/friends/{id}/favorite", friendshipId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("favorite", true)))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.favorite").value(true));
    }

    @Test
    void setFavorite_false_returnsFavoriteFalse() throws Exception {
        String token = registerAndGetToken("ben", "Ben", "Shaw");
        registerAndGetToken("clara", "Clara", "Lane");
        Long friendshipId = addFriendAndGetId(token, getUserId("clara"));

        mockMvc.perform(patch("/api/friends/{id}/favorite", friendshipId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("favorite", true)))
                        .header("Authorization", "Bearer " + token));

        mockMvc.perform(patch("/api/friends/{id}/favorite", friendshipId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(Map.of("favorite", false)))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.favorite").value(false));
    }

    // ── user profiles ─────────────────────────────────────────────────────────

    @Test
    void getOwnProfile_returnsCorrectData() throws Exception {
        String token = registerAndGetToken("diana", "Diana", "Prince");

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("diana"))
                .andExpect(jsonPath("$.firstName").value("Diana"))
                .andExpect(jsonPath("$.lastName").value("Prince"))
                .andExpect(jsonPath("$.hasAvatar").value(false));
    }

    @Test
    void getOwnProfile_withAvatar_hasAvatarTrue() throws Exception {
        String token = registerAndGetToken("ethan", "Ethan", "Hunt");
        Long userId = getUserId("ethan");

        byte[] jpegBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3};
        MockMultipartFile avatar = new MockMultipartFile("avatar", "photo.jpg", "image/jpeg", jpegBytes);

        mockMvc.perform(multipart("/api/users/{id}/avatar", userId)
                .file(avatar)
                .header("Authorization", "Bearer " + token));

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.hasAvatar").value(true));
    }

    @Test
    void getOtherUserProfile_returnsCorrectData() throws Exception {
        String token1 = registerAndGetToken("fiona", "Fiona", "Apple");
        registerAndGetToken("george", "George", "Blaine");
        Long georgeId = getUserId("george");

        mockMvc.perform(get("/api/users/{id}", georgeId)
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("george"))
                .andExpect(jsonPath("$.firstName").value("George"))
                .andExpect(jsonPath("$.lastName").value("Blaine"));
    }

    @Test
    void getProfile_notFound_returnsNotFound() throws Exception {
        String token = registerAndGetToken("harry", "Harry", "Stone");

        mockMvc.perform(get("/api/users/{id}", 999999L)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void getOwnProfile_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/users/me"))
                .andExpect(status().isUnauthorized());
    }

    // ── avatar accessible for friend ──────────────────────────────────────────

    @Test
    void friendCanAccessAvatar_returnsOk() throws Exception {
        // user1 uploads an avatar
        String token1 = registerAndGetToken("ivan", "Ivan", "Petrov");
        Long ivan = getUserId("ivan");
        byte[] jpegBytes = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3};
        MockMultipartFile avatar = new MockMultipartFile("avatar", "photo.jpg", "image/jpeg", jpegBytes);
        mockMvc.perform(multipart("/api/users/{id}/avatar", ivan)
                .file(avatar)
                .header("Authorization", "Bearer " + token1));

        // user2 adds user1 as friend
        String token2 = registerAndGetToken("julia", "Julia", "Ivanova");
        addFriendAndGetId(token2, ivan);

        // user2 (friend) can access user1's avatar
        mockMvc.perform(get("/api/users/{id}/avatar", ivan)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"));
    }
}
