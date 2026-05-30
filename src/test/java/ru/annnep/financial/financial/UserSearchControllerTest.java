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
import ru.annnep.financial.financial.dto.AddFriendRequest;
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.repository.*;

import static org.hamcrest.Matchers.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class UserSearchControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired private UserRepository userRepository;
    @Autowired private FriendshipRepository friendshipRepository;
    @Autowired private UserAvatarRepository avatarRepository;
    @Autowired private TransferRepository transferRepository;
    @Autowired private ExpenseRepository expenseRepository;
    @Autowired private IncomeRepository incomeRepository;
    @Autowired private AccountRepository accountRepository;
    @Autowired private UserAchievementRepository userAchievementRepository;
    @Autowired private UserStreakRepository userStreakRepository;
    @Autowired private NotificationRepository notificationRepository;
    @Autowired private NotificationSettingsRepository notificationSettingsRepository;
    @Autowired private UserCategoryOverrideRepository userCategoryOverrideRepository;
    @Autowired private ContactRepository contactRepository;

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

    private void addFriend(String ownerToken, Long friendUserId) throws Exception {
        AddFriendRequest req = new AddFriendRequest();
        req.setUserId(friendUserId);

        mockMvc.perform(post("/api/friends")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + ownerToken))
                .andExpect(status().isCreated());
    }

    // ── поиск по имени ────────────────────────────────────────────────────────

    @Test
    void search_byFirstName_fullMatch() throws Exception {
        String token = registerAndGetToken("owner1", "Владелец", "Тестов");
        registerAndGetToken("target1", "Александр", "Иванов");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "Александр")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].firstName").value("Александр"))
                .andExpect(jsonPath("$[0].lastName").value("Иванов"));
    }

    @Test
    void search_byFirstName_partialMatch() throws Exception {
        String token = registerAndGetToken("owner2", "Владелец", "Тестов");
        registerAndGetToken("target2", "Александр", "Иванов");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "Алекс")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("target2"));
    }

    @Test
    void search_byFirstName_caseInsensitive() throws Exception {
        String token = registerAndGetToken("owner3", "Владелец", "Тестов");
        registerAndGetToken("target3", "Александр", "Иванов");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "александр")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("target3"));
    }

    // ── поиск по фамилии ─────────────────────────────────────────────────────

    @Test
    void search_byLastName_fullMatch() throws Exception {
        String token = registerAndGetToken("owner4", "Владелец", "Тестов");
        registerAndGetToken("target4", "Мария", "Петрова");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "Петрова")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].firstName").value("Мария"));
    }

    @Test
    void search_byLastName_partialMatch() throws Exception {
        String token = registerAndGetToken("owner5", "Владелец", "Тестов");
        registerAndGetToken("target5", "Мария", "Петрова");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "Петр")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("target5"));
    }

    // ── поиск по username ────────────────────────────────────────────────────

    @Test
    void search_byUsername_fullMatch() throws Exception {
        String token = registerAndGetToken("owner6", "Владелец", "Тестов");
        registerAndGetToken("cool_user", "Дмитрий", "Сидоров");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "cool_user")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("cool_user"));
    }

    @Test
    void search_byUsername_partialMatch() throws Exception {
        String token = registerAndGetToken("owner7", "Владелец", "Тестов");
        registerAndGetToken("cool_user2", "Дмитрий", "Сидоров");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "cool_us")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("cool_user2"));
    }

    @Test
    void search_byUsername_caseInsensitive() throws Exception {
        String token = registerAndGetToken("owner8", "Владелец", "Тестов");
        registerAndGetToken("CoolNick", "Олег", "Козлов");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "coolnick")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("CoolNick"));
    }

    // ── поиск по имени + фамилии (полная строка) ─────────────────────────────

    @Test
    void search_byFullName_firstNameAndLastName() throws Exception {
        String token = registerAndGetToken("owner9", "Владелец", "Тестов");
        registerAndGetToken("ivan_p", "Иван", "Петров");
        registerAndGetToken("ivan_s", "Иван", "Сидоров");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "Иван Петров")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("ivan_p"));
    }

    @Test
    void search_byFullName_lastNameAndFirstName() throws Exception {
        String token = registerAndGetToken("owner10", "Владелец", "Тестов");
        registerAndGetToken("anna_k", "Анна", "Кузнецова");
        registerAndGetToken("anna_i", "Анна", "Иванова");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "Кузнецова Анна")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("anna_k"));
    }

    @Test
    void search_byFullName_caseInsensitive() throws Exception {
        String token = registerAndGetToken("owner11", "Владелец", "Тестов");
        registerAndGetToken("target11", "Сергей", "Волков");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "сергей волков")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("target11"));
    }

    // ── исключение текущего пользователя ─────────────────────────────────────

    @Test
    void search_excludesCurrentUser_byUsername() throws Exception {
        String token = registerAndGetToken("selfuser", "Я", "Сам");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "selfuser")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void search_excludesCurrentUser_byFirstName() throws Exception {
        String token = registerAndGetToken("selfuser2", "Уникальноеимя", "Фамилия");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "Уникальноеимя")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    // ── множественные результаты ─────────────────────────────────────────────

    @Test
    void search_returnsMultipleMatches() throws Exception {
        String token = registerAndGetToken("owner12", "Владелец", "Тестов");
        registerAndGetToken("ivan1", "Иван", "Иванов");
        registerAndGetToken("ivan2", "Иван", "Петров");
        registerAndGetToken("ivan3", "Иван", "Сидоров");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "Иван")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void search_matchesAcrossDifferentFields() throws Exception {
        String token = registerAndGetToken("owner13", "Владелец", "Тестов");
        registerAndGetToken("alex_user", "Другое", "Имя");          // username содержит "alex"
        registerAndGetToken("someone", "Alex", "Johnson");            // firstName содержит "Alex"
        registerAndGetToken("noone", "Пётр", "Кузнецов");            // ничего не совпадает

        mockMvc.perform(get("/api/users/search")
                        .param("query", "alex")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].username", containsInAnyOrder("alex_user", "someone")));
    }

    // ── пустой и отсутствующий результат ─────────────────────────────────────

    @Test
    void search_noMatch_returnsEmptyList() throws Exception {
        String token = registerAndGetToken("owner14", "Владелец", "Тестов");
        registerAndGetToken("target14", "Анна", "Смирнова");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "несуществующий12345")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void search_emptyQuery_returnsAllExceptSelf() throws Exception {
        String token = registerAndGetToken("owner15", "Владелец", "Тестов");
        registerAndGetToken("user15a", "Анна", "Иванова");
        registerAndGetToken("user15b", "Пётр", "Сидоров");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    // ── формат ответа ────────────────────────────────────────────────────────

    @Test
    void search_responseContainsExpectedFields() throws Exception {
        String token = registerAndGetToken("owner16", "Владелец", "Тестов");
        registerAndGetToken("target16", "Елена", "Козлова");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "Елена")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].username").value("target16"))
                .andExpect(jsonPath("$[0].firstName").value("Елена"))
                .andExpect(jsonPath("$[0].lastName").value("Козлова"))
                .andExpect(jsonPath("$[0].email").value("target16@example.com"))
                .andExpect(jsonPath("$[0].hasAvatar").value(false))
                .andExpect(jsonPath("$[0].friend").value(false))
                .andExpect(jsonPath("$[0].password").doesNotExist());
    }

    // ── поле isFriend ────────────────────────────────────────────────────────

    @Test
    void search_isFriend_trueWhenFriend() throws Exception {
        String token = registerAndGetToken("owner18", "Владелец", "Тестов");
        registerAndGetToken("friend18", "Друг", "Дружный");
        Long friendId = getUserId("friend18");
        addFriend(token, friendId);

        mockMvc.perform(get("/api/users/search")
                        .param("query", "Друг")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("friend18"))
                .andExpect(jsonPath("$[0].friend").value(true));
    }

    @Test
    void search_isFriend_falseWhenNotFriend() throws Exception {
        String token = registerAndGetToken("owner19", "Владелец", "Тестов");
        registerAndGetToken("stranger19", "Чужой", "Человек");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "Чужой")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].username").value("stranger19"))
                .andExpect(jsonPath("$[0].friend").value(false));
    }

    @Test
    void search_isFriend_mixedResults() throws Exception {
        String token = registerAndGetToken("owner20", "Владелец", "Тестов");
        registerAndGetToken("friend20", "Тест", "Друг");
        registerAndGetToken("stranger20", "Тест", "Незнакомец");
        addFriend(token, getUserId("friend20"));

        mockMvc.perform(get("/api/users/search")
                        .param("query", "Тест")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[?(@.username=='friend20')].friend").value(true))
                .andExpect(jsonPath("$[?(@.username=='stranger20')].friend").value(false));
    }

    // ── безопасность ─────────────────────────────────────────────────────────

    @Test
    void search_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/users/search")
                        .param("query", "test"))
                .andExpect(status().isUnauthorized());
    }


    // ── спецсимволы в запросе ─────────────────────────────────────────────────

    @Test
    void search_withSpecialCharacters_doesNotFail() throws Exception {
        String token = registerAndGetToken("owner17", "Владелец", "Тестов");

        mockMvc.perform(get("/api/users/search")
                        .param("query", "%_")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }
}
