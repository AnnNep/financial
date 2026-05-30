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
import ru.annnep.financial.financial.dto.CategoryRequest;
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.UserCategoryOverrideRepository;
import ru.annnep.financial.financial.repository.UserRepository;

import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class TransactionFilterControllerTest {

    @Autowired private WebApplicationContext          context;
    @Autowired private UserRepository                 userRepository;
    @Autowired private CategoryRepository             categoryRepository;
    @Autowired private UserCategoryOverrideRepository overrideRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        overrideRepository.deleteAll();
        categoryRepository.findAll().stream()
                .filter(c -> !c.isSystem())
                .forEach(categoryRepository::delete);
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

    private Long createUserCategory(String token, String name, CategoryType type) throws Exception {
        CategoryRequest req = new CategoryRequest();
        req.setName(name);
        req.setType(type);
        String body = mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private int systemCategoryCount() {
        return (int) categoryRepository.findAll().stream().filter(Category::isSystem).count();
    }

    // ── structure ─────────────────────────────────────────────────────────────

    @Test
    void getFilters_containsCategoriesAndTransfers() throws Exception {
        String token = registerAndGetToken("alice");

        mockMvc.perform(get("/api/filters")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories").isArray())
                .andExpect(jsonPath("$.transfers").exists())
                .andExpect(jsonPath("$.transfers.name").value("Переводы"));
    }

    @Test
    void getFilters_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/filters"))
                .andExpect(status().isUnauthorized());
    }

    // ── categories in response ────────────────────────────────────────────────

    @Test
    void getFilters_newUser_containsAllSystemCategories() throws Exception {
        String token = registerAndGetToken("bob");
        int total = systemCategoryCount();

        mockMvc.perform(get("/api/filters")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories", hasSize(total)));
    }

    @Test
    void getFilters_withUserCategories_includesThemInList() throws Exception {
        String token = registerAndGetToken("carol");
        createUserCategory(token, "Моя еда",    CategoryType.EXPENSE);
        createUserCategory(token, "Мой фриланс", CategoryType.INCOME);
        int total = systemCategoryCount() + 2;

        mockMvc.perform(get("/api/filters")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories", hasSize(total)));
    }

    @Test
    void getFilters_doesNotIncludeOtherUsersCategories() throws Exception {
        String token1 = registerAndGetToken("dave");
        String token2 = registerAndGetToken("eve");
        createUserCategory(token1, "Dave private", CategoryType.EXPENSE);

        mockMvc.perform(get("/api/filters")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories", hasSize(systemCategoryCount())));
    }

    @Test
    void getFilters_categoryFields_containsTypeAndColor() throws Exception {
        String token = registerAndGetToken("frank");

        mockMvc.perform(get("/api/filters")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories[0].id").isNumber())
                .andExpect(jsonPath("$.categories[0].name").isString())
                .andExpect(jsonPath("$.categories[0].type").isString())
                .andExpect(jsonPath("$.categories[0].color").isString())
                .andExpect(jsonPath("$.categories[0].system").isBoolean());
    }

    // ── type filter ───────────────────────────────────────────────────────────

    @Test
    void getFilters_typeExpense_returnsOnlyExpenseCategories() throws Exception {
        String token = registerAndGetToken("grace");
        createUserCategory(token, "Моя еда",    CategoryType.EXPENSE);
        createUserCategory(token, "Мой фриланс", CategoryType.INCOME);

        mockMvc.perform(get("/api/filters")
                        .param("type", "EXPENSE")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories[?(@.type == 'INCOME')]").isEmpty())
                .andExpect(jsonPath("$.categories[?(@.type == 'EXPENSE')]").isNotEmpty())
                .andExpect(jsonPath("$.transfers.name").value("Переводы"));
    }

    @Test
    void getFilters_typeIncome_returnsOnlyIncomeCategories() throws Exception {
        String token = registerAndGetToken("henry");
        createUserCategory(token, "Транспорт", CategoryType.EXPENSE);
        createUserCategory(token, "Аренда",    CategoryType.INCOME);

        mockMvc.perform(get("/api/filters")
                        .param("type", "INCOME")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.categories[?(@.type == 'EXPENSE')]").isEmpty())
                .andExpect(jsonPath("$.categories[?(@.type == 'INCOME')]").isNotEmpty())
                .andExpect(jsonPath("$.transfers.name").value("Переводы"));
    }

    @Test
    void getFilters_typeFilter_doesNotAffectTransfersOption() throws Exception {
        String token = registerAndGetToken("iris");

        mockMvc.perform(get("/api/filters")
                        .param("type", "EXPENSE")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.transfers").exists())
                .andExpect(jsonPath("$.transfers.name").value("Переводы"));
    }

    // ── user overrides reflected in filters ───────────────────────────────────

    @Test
    void getFilters_appliesUserOverrideToSystemCategory() throws Exception {
        String token    = registerAndGetToken("jack");
        Long systemId   = categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .findFirst().orElseThrow().getId();

        CategoryRequest req = new CategoryRequest();
        req.setName("Моё название");
        mockMvc.perform(patch("/api/categories/{id}", systemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        String body = mockMvc.perform(get("/api/filters")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        var categories = objectMapper.readTree(body).get("categories");
        boolean found = false;
        for (var node : categories) {
            if (node.get("id").asLong() == systemId) {
                assertEquals("Моё название", node.get("name").asText());
                found = true;
                break;
            }
        }
        assertTrue(found, "System category id=" + systemId + " not found in filters response");
    }

    @Test
    void getFilters_overrideIsPerUser_otherUserSeesOriginalName() throws Exception {
        String token1 = registerAndGetToken("kate");
        String token2 = registerAndGetToken("liam");
        Long systemId = categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .findFirst().orElseThrow().getId();

        // Сохраняем оригинальное название через token2 (у него ещё нет оверрайда)
        String originalName = objectMapper.readTree(
                mockMvc.perform(get("/api/categories/{id}", systemId)
                                .header("Authorization", "Bearer " + token2))
                        .andReturn().getResponse().getContentAsString()
        ).get("name").asText();

        // token1 переименовывает системную категорию через оверрайд
        CategoryRequest req = new CategoryRequest();
        req.setName("Только моё");
        mockMvc.perform(patch("/api/categories/{id}", systemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk());

        // token2 видит оригинальное название в фильтрах
        String body2 = mockMvc.perform(get("/api/filters")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        var categories2 = objectMapper.readTree(body2).get("categories");
        boolean found = false;
        for (var node : categories2) {
            if (node.get("id").asLong() == systemId) {
                assertEquals(originalName, node.get("name").asText());
                found = true;
                break;
            }
        }
        assertTrue(found, "System category id=" + systemId + " not found in filters response");
    }
}
