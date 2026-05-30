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
import ru.annnep.financial.financial.dto.AccountRequest;
import ru.annnep.financial.financial.dto.CategoryRequest;
import ru.annnep.financial.financial.dto.ExpenseRequest;
import ru.annnep.financial.financial.dto.IncomeRequest;
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.entity.Category;
import ru.annnep.financial.financial.entity.CategoryType;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.CategoryRepository;
import ru.annnep.financial.financial.repository.ExpenseRepository;
import ru.annnep.financial.financial.repository.IncomeRepository;
import ru.annnep.financial.financial.repository.UserCategoryOverrideRepository;
import ru.annnep.financial.financial.repository.UserRepository;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class CategoryControllerTest {

    @Autowired private WebApplicationContext           context;
    @Autowired private UserRepository                  userRepository;
    @Autowired private CategoryRepository              categoryRepository;
    @Autowired private UserCategoryOverrideRepository  overrideRepository;
    @Autowired private ExpenseRepository               expenseRepository;
    @Autowired private IncomeRepository                incomeRepository;
    @Autowired private AccountRepository               accountRepository;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private MockMvc mockMvc;

    /** Количество системных категорий из миграции */
    private int systemCategoryCount;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        expenseRepository.deleteAll();
        incomeRepository.deleteAll();
        overrideRepository.deleteAll();
        categoryRepository.findAll().stream()
                .filter(c -> !c.isSystem())
                .forEach(c -> categoryRepository.delete(c));
        accountRepository.deleteAll();
        userRepository.deleteAll();

        systemCategoryCount = (int) categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .count();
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

    private Long createCategoryAndGetId(String token, String name) throws Exception {
        return createCategoryAndGetId(token, name, CategoryType.EXPENSE, null);
    }

    private Long createCategoryAndGetId(String token, String name, String color) throws Exception {
        return createCategoryAndGetId(token, name, CategoryType.EXPENSE, color);
    }

    private Long createCategoryAndGetId(String token, String name, CategoryType type, String color) throws Exception {
        CategoryRequest req = new CategoryRequest();
        req.setName(name);
        req.setType(type);
        req.setColor(color);

        String body = mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        return objectMapper.readTree(body).get("id").asLong();
    }

    private Long getAnySystemCategoryId(CategoryType type) {
        return categoryRepository.findAll().stream()
                .filter(Category::isSystem)
                .filter(c -> c.getType() == type)
                .findFirst()
                .orElseThrow()
                .getId();
    }

    /** Возвращает системную EXPENSE-категорию (для обратной совместимости с большинством тестов) */
    private Long getAnySystemCategoryId() {
        return getAnySystemCategoryId(CategoryType.EXPENSE);
    }

    // ── system categories ─────────────────────────────────────────────────────

    @Test
    void systemCategories_atLeastTen_existAfterMigration() {
        assert systemCategoryCount >= 10
                : "Expected at least 10 system categories, got " + systemCategoryCount;
    }

    // ── list ──────────────────────────────────────────────────────────────────

    @Test
    void getAll_newUser_returnsOnlySystemCategories() throws Exception {
        String token = registerAndGetToken("alice");

        mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(systemCategoryCount)));
    }

    @Test
    void getAll_withCustomCategories_returnsSystemPlusOwn() throws Exception {
        String token = registerAndGetToken("bob");
        createCategoryAndGetId(token, "Моя категория 1");
        createCategoryAndGetId(token, "Моя категория 2");

        mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(systemCategoryCount + 2)));
    }

    @Test
    void getAll_doesNotIncludeOtherUsersCategories() throws Exception {
        String token1 = registerAndGetToken("carol");
        String token2 = registerAndGetToken("dave");

        createCategoryAndGetId(token1, "Carol private");

        // Dave should see only system categories, not Carol's
        mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(systemCategoryCount)));
    }

    @Test
    void getAll_systemCategoriesHaveSystemFlagTrue() throws Exception {
        String token = registerAndGetToken("eve");

        mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].system").value(true));
    }

    @Test
    void getAll_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isUnauthorized());
    }

    // ── get by id ─────────────────────────────────────────────────────────────

    @Test
    void getById_systemCategory_returnsOk() throws Exception {
        String token = registerAndGetToken("frank");
        Long systemId = getAnySystemCategoryId();

        mockMvc.perform(get("/api/categories/{id}", systemId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(systemId))
                .andExpect(jsonPath("$.system").value(true));
    }

    @Test
    void getById_ownCategory_returnsOk() throws Exception {
        String token = registerAndGetToken("grace");
        Long id = createCategoryAndGetId(token, "Хобби");

        mockMvc.perform(get("/api/categories/{id}", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Хобби"))
                .andExpect(jsonPath("$.system").value(false));
    }

    @Test
    void getById_anotherUsersCategory_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("henry");
        String token2 = registerAndGetToken("iris");
        Long id = createCategoryAndGetId(token1, "Henry secret");

        mockMvc.perform(get("/api/categories/{id}", id)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    void getById_nonExistent_returnsNotFound() throws Exception {
        String token = registerAndGetToken("jack");

        mockMvc.perform(get("/api/categories/{id}", 999999L)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    // ── create ────────────────────────────────────────────────────────────────

    @Test
    void create_validRequest_returnsCreatedWithSystemFalse() throws Exception {
        String token = registerAndGetToken("kate");
        CategoryRequest req = new CategoryRequest();
        req.setName("Фриланс");
        req.setType(CategoryType.INCOME);

        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.name").value("Фриланс"))
                .andExpect(jsonPath("$.type").value("INCOME"))
                .andExpect(jsonPath("$.system").value(false));
    }

    @Test
    void create_missingType_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("kate2");
        CategoryRequest req = new CategoryRequest();
        req.setName("Без типа");

        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_blankName_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("liam");
        CategoryRequest req = new CategoryRequest();
        req.setName("   ");
        req.setType(CategoryType.EXPENSE);

        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_withoutAuth_returnsUnauthorized() throws Exception {
        CategoryRequest req = new CategoryRequest();
        req.setName("Test");

        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isUnauthorized());
    }

    // ── update ────────────────────────────────────────────────────────────────

    @Test
    void update_ownCategory_returnsUpdated() throws Exception {
        String token = registerAndGetToken("mia");
        Long id = createCategoryAndGetId(token, "Старое название");

        CategoryRequest req = new CategoryRequest();
        req.setName("Новое название");

        mockMvc.perform(put("/api/categories/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Новое название"));
    }

    @Test
    void update_systemCategory_createsPersonalOverride() throws Exception {
        String token = registerAndGetToken("noah");
        Long systemId = getAnySystemCategoryId();

        CategoryRequest req = new CategoryRequest();
        req.setName("Моё жильё");
        req.setColor("#E91E63");

        mockMvc.perform(put("/api/categories/{id}", systemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(systemId))
                .andExpect(jsonPath("$.name").value("Моё жильё"))
                .andExpect(jsonPath("$.color").value("#E91E63"))
                .andExpect(jsonPath("$.system").value(true));
    }

    @Test
    void update_anotherUsersCategory_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("olivia");
        String token2 = registerAndGetToken("peter");
        Long id = createCategoryAndGetId(token1, "Olivia category");

        CategoryRequest req = new CategoryRequest();
        req.setName("Hijacked");

        mockMvc.perform(put("/api/categories/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    void update_blankName_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("quinn");
        Long id = createCategoryAndGetId(token, "Valid");

        CategoryRequest req = new CategoryRequest();
        req.setName("");

        mockMvc.perform(put("/api/categories/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    // ── delete ────────────────────────────────────────────────────────────────

    @Test
    void delete_ownCategory_returnsNoContent() throws Exception {
        String token = registerAndGetToken("rose");
        Long id = createCategoryAndGetId(token, "Временная");

        mockMvc.perform(delete("/api/categories/{id}", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/categories/{id}", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_systemCategory_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("sam");
        Long systemId = getAnySystemCategoryId();

        mockMvc.perform(delete("/api/categories/{id}", systemId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void delete_anotherUsersCategory_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("tina");
        String token2 = registerAndGetToken("uma");
        Long id = createCategoryAndGetId(token1, "Tina category");

        mockMvc.perform(delete("/api/categories/{id}", id)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_nonExistent_returnsNotFound() throws Exception {
        String token = registerAndGetToken("victor");

        mockMvc.perform(delete("/api/categories/{id}", 999999L)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(delete("/api/categories/{id}", 1L))
                .andExpect(status().isUnauthorized());
    }

    // ── color ─────────────────────────────────────────────────────────────────

    @Test
    void create_withColor_returnsColorInResponse() throws Exception {
        String token = registerAndGetToken("wendy");
        CategoryRequest req = new CategoryRequest();
        req.setName("Цветная категория");
        req.setType(CategoryType.EXPENSE);
        req.setColor("#FF5733");

        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.color").value("#FF5733"));
    }

    @Test
    void create_withoutColor_returnsDefaultColor() throws Exception {
        String token = registerAndGetToken("xavier");
        CategoryRequest req = new CategoryRequest();
        req.setName("Без цвета");
        req.setType(CategoryType.EXPENSE);

        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.color").value("#607D8B"));
    }

    @Test
    void create_withInvalidColor_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("yara");
        CategoryRequest req = new CategoryRequest();
        req.setName("Неверный цвет");
        req.setColor("red");

        mockMvc.perform(post("/api/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_withColor_updatesColor() throws Exception {
        String token = registerAndGetToken("zoe");
        Long id = createCategoryAndGetId(token, "Обновить цвет", "#AAAAAA");

        CategoryRequest req = new CategoryRequest();
        req.setName("Обновить цвет");
        req.setColor("#123456");

        mockMvc.perform(put("/api/categories/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.color").value("#123456"));
    }

    @Test
    void update_withoutColor_keepsExistingColor() throws Exception {
        String token = registerAndGetToken("alan");
        Long id = createCategoryAndGetId(token, "Сохранить цвет", "#BBCCDD");

        CategoryRequest req = new CategoryRequest();
        req.setName("Сохранить цвет");

        mockMvc.perform(put("/api/categories/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.color").value("#BBCCDD"));
    }

    @Test
    void systemCategories_haveNonNullColors() throws Exception {
        String token = registerAndGetToken("ben");

        mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].color").isNotEmpty());
    }

    // ── getAll returns color ───────────────────────────────────────────────────

    @Test
    void getAll_returnsColorForUserCategory() throws Exception {
        String token = registerAndGetToken("chloe");
        Long catId = createCategoryAndGetId(token, "Цветная", "#E91E63");

        String body = mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        boolean found = false;
        for (var node : objectMapper.readTree(body)) {
            if (node.get("id").asLong() == catId) {
                assertEquals("#E91E63", node.get("color").asText());
                found = true;
                break;
            }
        }
        assertTrue(found, "User category id=" + catId + " not found in getAll response");
    }

    @Test
    void getAll_returnsDefaultColorWhenNotSpecified() throws Exception {
        String token = registerAndGetToken("diana");
        Long catId = createCategoryAndGetId(token, "Без цвета");

        String body = mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        boolean found = false;
        for (var node : objectMapper.readTree(body)) {
            if (node.get("id").asLong() == catId) {
                assertEquals("#607D8B", node.get("color").asText());
                found = true;
                break;
            }
        }
        assertTrue(found, "User category id=" + catId + " not found in getAll response");
    }

    // ── update via PATCH ──────────────────────────────────────────────────────

    @Test
    void patch_ownCategory_returnsUpdated() throws Exception {
        String token = registerAndGetToken("ethan");
        Long id = createCategoryAndGetId(token, "Старое");

        CategoryRequest req = new CategoryRequest();
        req.setName("Новое");

        mockMvc.perform(patch("/api/categories/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Новое"));
    }

    @Test
    void patch_withColor_updatesColor() throws Exception {
        String token = registerAndGetToken("fiona");
        Long id = createCategoryAndGetId(token, "Категория", "#AAAAAA");

        CategoryRequest req = new CategoryRequest();
        req.setName("Категория");
        req.setColor("#E91E63");

        mockMvc.perform(patch("/api/categories/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.color").value("#E91E63"));
    }

    @Test
    void patch_systemCategory_createsPersonalOverride() throws Exception {
        String token = registerAndGetToken("george");
        Long systemId = getAnySystemCategoryId();

        CategoryRequest req = new CategoryRequest();
        req.setName("Моё название");
        req.setColor("#3F51B5");

        mockMvc.perform(patch("/api/categories/{id}", systemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Моё название"))
                .andExpect(jsonPath("$.color").value("#3F51B5"))
                .andExpect(jsonPath("$.system").value(true));
    }

    @Test
    void patch_anotherUsersCategory_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("hannah");
        String token2 = registerAndGetToken("ivan");
        Long id = createCategoryAndGetId(token1, "Hannah category");

        CategoryRequest req = new CategoryRequest();
        req.setName("Hijacked");

        mockMvc.perform(patch("/api/categories/{id}", id)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    void patch_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(patch("/api/categories/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    // ── type filter ───────────────────────────────────────────────────────────

    @Test
    void getAll_filterByExpense_returnsOnlyExpenseCategories() throws Exception {
        String token = registerAndGetToken("type1");
        createCategoryAndGetId(token, "Моя еда",    CategoryType.EXPENSE, null);
        createCategoryAndGetId(token, "Мой фриланс", CategoryType.INCOME,  null);

        mockMvc.perform(get("/api/categories")
                        .param("type", "EXPENSE")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.type == 'INCOME')]").isEmpty())
                .andExpect(jsonPath("$[?(@.type == 'EXPENSE')]").isNotEmpty());
    }

    @Test
    void getAll_filterByIncome_returnsOnlyIncomeCategories() throws Exception {
        String token = registerAndGetToken("type2");
        createCategoryAndGetId(token, "Моя еда",    CategoryType.EXPENSE, null);
        createCategoryAndGetId(token, "Мой фриланс", CategoryType.INCOME,  null);

        mockMvc.perform(get("/api/categories")
                        .param("type", "INCOME")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.type == 'EXPENSE')]").isEmpty())
                .andExpect(jsonPath("$[?(@.type == 'INCOME')]").isNotEmpty());
    }

    @Test
    void getAll_noFilter_returnsBothTypes() throws Exception {
        String token = registerAndGetToken("type3");
        createCategoryAndGetId(token, "Расход", CategoryType.EXPENSE, null);
        createCategoryAndGetId(token, "Доход",  CategoryType.INCOME,  null);

        mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.type == 'EXPENSE')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.type == 'INCOME')]").isNotEmpty());
    }

    @Test
    void create_expenseCategory_hasExpenseType() throws Exception {
        String token = registerAndGetToken("type4");
        Long id = createCategoryAndGetId(token, "Транспорт пользователя", CategoryType.EXPENSE, null);

        mockMvc.perform(get("/api/categories/{id}", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("EXPENSE"));
    }

    @Test
    void create_incomeCategory_hasIncomeType() throws Exception {
        String token = registerAndGetToken("type5");
        Long id = createCategoryAndGetId(token, "Аренда", CategoryType.INCOME, null);

        mockMvc.perform(get("/api/categories/{id}", id)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("INCOME"));
    }

    @Test
    void systemExpenseCategories_haveExpenseType() throws Exception {
        String token = registerAndGetToken("type6");

        mockMvc.perform(get("/api/categories")
                        .param("type", "EXPENSE")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.system == true && @.type == 'EXPENSE')]").isNotEmpty());
    }

    @Test
    void systemIncomeCategories_haveIncomeType() throws Exception {
        String token = registerAndGetToken("type7");

        mockMvc.perform(get("/api/categories")
                        .param("type", "INCOME")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.system == true && @.type == 'INCOME')]").isNotEmpty());
    }

    // ── system category override isolation ────────────────────────────────────

    @Test
    void override_isPerUser_doesNotAffectOtherUsers() throws Exception {
        String token1 = registerAndGetToken("julia");
        String token2 = registerAndGetToken("kevin");
        Long systemId = getAnySystemCategoryId();

        String originalName = mockMvc.perform(get("/api/categories/{id}", systemId)
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String nameBefore = objectMapper.readTree(originalName).get("name").asText();

        // User1 renames system category
        CategoryRequest req = new CategoryRequest();
        req.setName("Только для меня");
        mockMvc.perform(patch("/api/categories/{id}", systemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Только для меня"));

        // User2 still sees the original name
        mockMvc.perform(get("/api/categories/{id}", systemId)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(nameBefore));
    }

    @Test
    void override_getAll_returnsOverriddenNameForSystemCategory() throws Exception {
        String token = registerAndGetToken("laura");
        Long systemId = getAnySystemCategoryId();

        CategoryRequest req = new CategoryRequest();
        req.setName("Переименованная");
        req.setColor("#009688");
        mockMvc.perform(patch("/api/categories/{id}", systemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        String body = mockMvc.perform(get("/api/categories")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        boolean found = false;
        for (var node : objectMapper.readTree(body)) {
            if (node.get("id").asLong() == systemId) {
                assertEquals("Переименованная", node.get("name").asText());
                assertEquals("#009688", node.get("color").asText());
                found = true;
                break;
            }
        }
        assertTrue(found, "System category id=" + systemId + " not found in getAll response");
    }

    // ── helpers for cascade delete tests ─────────────────────────────────────

    private Long createAccount(String token, String name, BigDecimal balance) throws Exception {
        AccountRequest req = new AccountRequest();
        req.setName(name);
        req.setBalance(balance);
        String body = mockMvc.perform(post("/api/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private void createExpense(String token, Long accountId, Long categoryId, BigDecimal amount) throws Exception {
        ExpenseRequest req = new ExpenseRequest();
        req.setAccountId(accountId);
        req.setCategoryId(categoryId);
        req.setAmount(amount);
        mockMvc.perform(post("/api/expenses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    private void createIncome(String token, Long accountId, Long categoryId, BigDecimal amount) throws Exception {
        IncomeRequest req = new IncomeRequest();
        req.setAccountId(accountId);
        req.setCategoryId(categoryId);
        req.setAmount(amount);
        mockMvc.perform(post("/api/incomes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated());
    }

    private BigDecimal getAccountBalance(String token, Long accountId) throws Exception {
        String body = mockMvc.perform(get("/api/accounts/{id}", accountId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new BigDecimal(objectMapper.readTree(body).get("balance").asText());
    }

    // ── delete cascades ───────────────────────────────────────────────────────

    @Test
    void override_secondUpdate_replacesFirstOverride() throws Exception {
        String token = registerAndGetToken("mark");
        Long systemId = getAnySystemCategoryId();

        CategoryRequest first = new CategoryRequest();
        first.setName("Первое");
        mockMvc.perform(patch("/api/categories/{id}", systemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(first))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        CategoryRequest second = new CategoryRequest();
        second.setName("Второе");
        mockMvc.perform(patch("/api/categories/{id}", systemId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(second))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Второе"));

        mockMvc.perform(get("/api/categories/{id}", systemId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Второе"));
    }

    @Test
    void delete_categoryWithExpenses_deletesExpensesAndRestoresBalance() throws Exception {
        String token   = registerAndGetToken("nina");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("1000.00"));
        Long catId     = createCategoryAndGetId(token, "Еда");

        createExpense(token, accountId, catId, new BigDecimal("200.00"));
        createExpense(token, accountId, catId, new BigDecimal("300.00"));
        // balance now: 1000 - 200 - 300 = 500

        mockMvc.perform(delete("/api/categories/{id}", catId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // category gone
        mockMvc.perform(get("/api/categories/{id}", catId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());

        // balance restored
        assertEquals(0, new BigDecimal("1000.00").compareTo(getAccountBalance(token, accountId)));
    }

    @Test
    void delete_categoryWithIncomes_deletesIncomesAndRestoresBalance() throws Exception {
        String token   = registerAndGetToken("omar");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("500.00"));
        Long catId     = createCategoryAndGetId(token, "Зарплата", CategoryType.INCOME, null);

        createIncome(token, accountId, catId, new BigDecimal("1000.00"));
        createIncome(token, accountId, catId, new BigDecimal("500.00"));
        // balance now: 500 + 1000 + 500 = 2000

        mockMvc.perform(delete("/api/categories/{id}", catId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        assertEquals(0, new BigDecimal("500.00").compareTo(getAccountBalance(token, accountId)));
    }

    @Test
    void delete_categoryWithExpensesAndIncomes_restoresBothBalances() throws Exception {
        String token      = registerAndGetToken("petra");
        Long accountId    = createAccount(token, "Счёт", new BigDecimal("1000.00"));
        Long expCatId     = createCategoryAndGetId(token, "Расход смеш", CategoryType.EXPENSE, null);
        Long incCatId     = createCategoryAndGetId(token, "Доход смеш",  CategoryType.INCOME,  null);

        createExpense(token, accountId, expCatId, new BigDecimal("400.00")); // 1000 - 400 = 600
        createIncome(token, accountId, incCatId,  new BigDecimal("200.00")); // 600 + 200 = 800

        mockMvc.perform(delete("/api/categories/{id}", expCatId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent()); // expense deleted → +400 → 1200

        mockMvc.perform(delete("/api/categories/{id}", incCatId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent()); // income deleted → -200 → 1000

        assertEquals(0, new BigDecimal("1000.00").compareTo(getAccountBalance(token, accountId)));
    }

    @Test
    void delete_categoryWithNoTransactions_succeeds() throws Exception {
        String token = registerAndGetToken("rachel");
        Long catId   = createCategoryAndGetId(token, "Пустая категория");

        mockMvc.perform(delete("/api/categories/{id}", catId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_onlyDeletesTransactionsOfThatCategory() throws Exception {
        String token   = registerAndGetToken("simon");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("1000.00"));
        Long catToDelete = createCategoryAndGetId(token, "Удаляемая");
        Long catToKeep   = getAnySystemCategoryId();

        createExpense(token, accountId, catToDelete, new BigDecimal("100.00")); // будет удалён
        createExpense(token, accountId, catToKeep,   new BigDecimal("200.00")); // остаётся
        // balance: 1000 - 100 - 200 = 700

        mockMvc.perform(delete("/api/categories/{id}", catToDelete)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        // только расход catToDelete восстановлен: 700 + 100 = 800
        assertEquals(0, new BigDecimal("800.00").compareTo(getAccountBalance(token, accountId)));

        // расход catToKeep остался
        mockMvc.perform(get("/api/expenses")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].categoryId").value(catToKeep));
    }
}
