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
import ru.annnep.financial.financial.dto.UpdateProfileRequest;
import ru.annnep.financial.financial.repository.UserRepository;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class UpdateProfileControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository        userRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();
        userRepository.deleteAll();
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private String registerAndGetToken(String username, String email) throws Exception {
        RegisterRequest req = new RegisterRequest();
        req.setUsername(username);
        req.setEmail(email);
        req.setPassword("password");
        String body = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("token").asText();
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder post(String url) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(url);
    }

    // ── PATCH /api/users/me ───────────────────────────────────────────────────

    @Test
    void updateProfile_withoutAuth_returnsUnauthorized() throws Exception {
        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setFirstName("Иван");

        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void updateProfile_firstName_updatesAndReturnsNewValue() throws Exception {
        String token = registerAndGetToken("upd_fname", "upd_fname@example.com");

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setFirstName("Александр");

        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Александр"));
    }

    @Test
    void updateProfile_lastName_updatesAndReturnsNewValue() throws Exception {
        String token = registerAndGetToken("upd_lname", "upd_lname@example.com");

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setLastName("Смирнов");

        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").value("Смирнов"));
    }

    @Test
    void updateProfile_email_updatesAndReturnsNewValue() throws Exception {
        String token = registerAndGetToken("upd_email", "old@example.com");

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setEmail("new@example.com");

        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("new@example.com"));
    }

    @Test
    void updateProfile_allFields_updatesAll() throws Exception {
        String token = registerAndGetToken("upd_all", "upd_all@example.com");

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setEmail("updated@example.com");
        req.setFirstName("Мария");
        req.setLastName("Иванова");

        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("updated@example.com"))
                .andExpect(jsonPath("$.firstName").value("Мария"))
                .andExpect(jsonPath("$.lastName").value("Иванова"));
    }

    @Test
    void updateProfile_responseContainsAllExpectedFields() throws Exception {
        String token = registerAndGetToken("upd_fields", "upd_fields@example.com");

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setFirstName("Тест");

        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.username").value("upd_fields"))
                .andExpect(jsonPath("$.email").value("upd_fields@example.com"))
                .andExpect(jsonPath("$.firstName").value("Тест"))
                .andExpect(jsonPath("$.createdAt").isNotEmpty());
    }

    @Test
    void updateProfile_nullFields_doesNotOverwriteExistingValues() throws Exception {
        String token = registerAndGetToken("upd_null", "upd_null@example.com");

        // Set initial values
        UpdateProfileRequest initial = new UpdateProfileRequest();
        initial.setFirstName("Начальное");
        initial.setLastName("Значение");
        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(initial))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // Patch only lastName — firstName must remain unchanged
        UpdateProfileRequest partial = new UpdateProfileRequest();
        partial.setLastName("Новое");

        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(partial))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Начальное"))
                .andExpect(jsonPath("$.lastName").value("Новое"));
    }

    @Test
    void updateProfile_sameEmail_doesNotReturnConflict() throws Exception {
        String token = registerAndGetToken("upd_same_email", "same@example.com");

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setEmail("same@example.com"); // same as current

        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("same@example.com"));
    }

    @Test
    void updateProfile_emailTakenByOtherUser_returnsBadRequest() throws Exception {
        registerAndGetToken("upd_other", "taken@example.com");
        String token = registerAndGetToken("upd_mine", "mine@example.com");

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setEmail("taken@example.com");

        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateProfile_persistedAfterSubsequentGetMe() throws Exception {
        String token = registerAndGetToken("upd_persist", "upd_persist@example.com");

        UpdateProfileRequest req = new UpdateProfileRequest();
        req.setFirstName("Сохранённое");
        mockMvc.perform(patch("/api/users/me")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Сохранённое"));
    }
}
