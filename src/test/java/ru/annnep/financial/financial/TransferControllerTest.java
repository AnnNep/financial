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
import ru.annnep.financial.financial.dto.RegisterRequest;
import ru.annnep.financial.financial.dto.TransferRequest;
import ru.annnep.financial.financial.repository.AccountRepository;
import ru.annnep.financial.financial.repository.TransferRepository;
import ru.annnep.financial.financial.repository.UserRepository;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class TransferControllerTest {

    @Autowired private WebApplicationContext context;
    @Autowired private UserRepository        userRepository;
    @Autowired private AccountRepository     accountRepository;
    @Autowired private TransferRepository    transferRepository;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context)
                .apply(springSecurity())
                .build();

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
        String body = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("token").asText();
    }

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

    private Long createTransfer(String token, Long fromId, Long toId, BigDecimal amount) throws Exception {
        TransferRequest req = new TransferRequest();
        req.setFromAccountId(fromId);
        req.setToAccountId(toId);
        req.setAmount(amount);
        String body = mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private BigDecimal getAccountBalance(String token, Long accountId) throws Exception {
        String body = mockMvc.perform(get("/api/accounts/{id}", accountId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new BigDecimal(objectMapper.readTree(body).get("balance").asText());
    }

    // ── create ────────────────────────────────────────────────────────────────

    @Test
    void create_validRequest_returnsCreated() throws Exception {
        String token  = registerAndGetToken("alice");
        Long fromId   = createAccount(token, "Основной", new BigDecimal("1000.00"));
        Long toId     = createAccount(token, "Сбережения", BigDecimal.ZERO);

        TransferRequest req = new TransferRequest();
        req.setFromAccountId(fromId);
        req.setToAccountId(toId);
        req.setAmount(new BigDecimal("500.00"));
        req.setComment("Откладываю");

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.fromAccountId").value(fromId))
                .andExpect(jsonPath("$.toAccountId").value(toId))
                .andExpect(jsonPath("$.amount").value(500.00))
                .andExpect(jsonPath("$.comment").value("Откладываю"))
                .andExpect(jsonPath("$.date").isNotEmpty());
    }

    @Test
    void create_withExplicitDate_savesCorrectDate() throws Exception {
        String token = registerAndGetToken("bob");
        Long fromId  = createAccount(token, "Карта", new BigDecimal("1000.00"));
        Long toId    = createAccount(token, "Наличные", BigDecimal.ZERO);

        TransferRequest req = new TransferRequest();
        req.setFromAccountId(fromId);
        req.setToAccountId(toId);
        req.setAmount(new BigDecimal("100.00"));
        req.setDate(LocalDateTime.of(2024, 6, 15, 12, 0, 0));

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.date").value("2024-06-15T12:00:00"));
    }

    @Test
    void create_sameAccount_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("carol");
        Long accountId = createAccount(token, "Счёт", new BigDecimal("1000.00"));

        TransferRequest req = new TransferRequest();
        req.setFromAccountId(accountId);
        req.setToAccountId(accountId);
        req.setAmount(new BigDecimal("100.00"));

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_zeroAmount_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("dave");
        Long fromId  = createAccount(token, "Счёт 1", new BigDecimal("1000.00"));
        Long toId    = createAccount(token, "Счёт 2", BigDecimal.ZERO);

        TransferRequest req = new TransferRequest();
        req.setFromAccountId(fromId);
        req.setToAccountId(toId);
        req.setAmount(BigDecimal.ZERO);

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_negativeAmount_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("eve");
        Long fromId  = createAccount(token, "Счёт 1", new BigDecimal("1000.00"));
        Long toId    = createAccount(token, "Счёт 2", BigDecimal.ZERO);

        TransferRequest req = new TransferRequest();
        req.setFromAccountId(fromId);
        req.setToAccountId(toId);
        req.setAmount(new BigDecimal("-100.00"));

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_missingFromAccountId_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("frank");
        Long toId    = createAccount(token, "Счёт", BigDecimal.ZERO);

        TransferRequest req = new TransferRequest();
        req.setToAccountId(toId);
        req.setAmount(new BigDecimal("100.00"));

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_missingToAccountId_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("grace");
        Long fromId  = createAccount(token, "Счёт", new BigDecimal("1000.00"));

        TransferRequest req = new TransferRequest();
        req.setFromAccountId(fromId);
        req.setAmount(new BigDecimal("100.00"));

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_fromAccountBelongsToAnotherUser_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("henry");
        String token2 = registerAndGetToken("iris");
        Long fromId   = createAccount(token1, "Henry счёт", new BigDecimal("1000.00"));
        Long toId     = createAccount(token2, "Iris счёт", BigDecimal.ZERO);

        TransferRequest req = new TransferRequest();
        req.setFromAccountId(fromId);
        req.setToAccountId(toId);
        req.setAmount(new BigDecimal("100.00"));

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_toAccountBelongsToAnotherUser_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("jack");
        String token2 = registerAndGetToken("kate");
        Long fromId   = createAccount(token1, "Jack счёт", new BigDecimal("1000.00"));
        Long toId     = createAccount(token2, "Kate счёт", BigDecimal.ZERO);

        TransferRequest req = new TransferRequest();
        req.setFromAccountId(fromId);
        req.setToAccountId(toId);
        req.setAmount(new BigDecimal("100.00"));

        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req))
                        .header("Authorization", "Bearer " + token1))
                .andExpect(status().isNotFound());
    }

    @Test
    void create_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/transfers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    // ── get all ───────────────────────────────────────────────────────────────

    @Test
    void getAll_returnsOwnTransfers() throws Exception {
        String token = registerAndGetToken("liam");
        Long fromId  = createAccount(token, "Счёт 1", new BigDecimal("2000.00"));
        Long toId    = createAccount(token, "Счёт 2", BigDecimal.ZERO);
        createTransfer(token, fromId, toId, new BigDecimal("100.00"));
        createTransfer(token, fromId, toId, new BigDecimal("200.00"));

        mockMvc.perform(get("/api/transfers")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void getAll_doesNotReturnOtherUsersTransfers() throws Exception {
        String token1 = registerAndGetToken("mia");
        String token2 = registerAndGetToken("noah");
        Long fromId   = createAccount(token1, "Mia счёт 1", new BigDecimal("1000.00"));
        Long toId     = createAccount(token1, "Mia счёт 2", BigDecimal.ZERO);
        createTransfer(token1, fromId, toId, new BigDecimal("500.00"));

        mockMvc.perform(get("/api/transfers")
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void getAll_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/transfers"))
                .andExpect(status().isUnauthorized());
    }

    // ── get by id ─────────────────────────────────────────────────────────────

    @Test
    void getById_ownTransfer_returnsOk() throws Exception {
        String token = registerAndGetToken("olivia");
        Long fromId  = createAccount(token, "Счёт 1", new BigDecimal("1000.00"));
        Long toId    = createAccount(token, "Счёт 2", BigDecimal.ZERO);
        Long trId    = createTransfer(token, fromId, toId, new BigDecimal("300.00"));

        mockMvc.perform(get("/api/transfers/{id}", trId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(trId))
                .andExpect(jsonPath("$.fromAccountId").value(fromId))
                .andExpect(jsonPath("$.toAccountId").value(toId))
                .andExpect(jsonPath("$.amount").value(300.00));
    }

    @Test
    void getById_anotherUsersTransfer_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("peter");
        String token2 = registerAndGetToken("quinn");
        Long fromId   = createAccount(token1, "Peter счёт 1", new BigDecimal("1000.00"));
        Long toId     = createAccount(token1, "Peter счёт 2", BigDecimal.ZERO);
        Long trId     = createTransfer(token1, fromId, toId, new BigDecimal("100.00"));

        mockMvc.perform(get("/api/transfers/{id}", trId)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    void getById_nonExistentTransfer_returnsNotFound() throws Exception {
        String token = registerAndGetToken("rose");

        mockMvc.perform(get("/api/transfers/{id}", 999999L)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    // ── delete ────────────────────────────────────────────────────────────────

    @Test
    void delete_ownTransfer_returnsNoContent() throws Exception {
        String token = registerAndGetToken("sam");
        Long fromId  = createAccount(token, "Счёт 1", new BigDecimal("1000.00"));
        Long toId    = createAccount(token, "Счёт 2", BigDecimal.ZERO);
        Long trId    = createTransfer(token, fromId, toId, new BigDecimal("200.00"));

        mockMvc.perform(delete("/api/transfers/{id}", trId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/transfers/{id}", trId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_anotherUsersTransfer_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("tina");
        String token2 = registerAndGetToken("uma");
        Long fromId   = createAccount(token1, "Tina счёт 1", new BigDecimal("1000.00"));
        Long toId     = createAccount(token1, "Tina счёт 2", BigDecimal.ZERO);
        Long trId     = createTransfer(token1, fromId, toId, new BigDecimal("100.00"));

        mockMvc.perform(delete("/api/transfers/{id}", trId)
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(delete("/api/transfers/{id}", 1L))
                .andExpect(status().isUnauthorized());
    }

    // ── balance changes ───────────────────────────────────────────────────────

    @Test
    void create_decreasesFromAccountBalance() throws Exception {
        String token = registerAndGetToken("victor");
        Long fromId  = createAccount(token, "Источник", new BigDecimal("1000.00"));
        Long toId    = createAccount(token, "Цель", BigDecimal.ZERO);

        createTransfer(token, fromId, toId, new BigDecimal("300.00"));

        assertEquals(0, new BigDecimal("700.00").compareTo(getAccountBalance(token, fromId)),
                "From account balance should decrease by transfer amount");
    }

    @Test
    void create_increasesToAccountBalance() throws Exception {
        String token = registerAndGetToken("wendy");
        Long fromId  = createAccount(token, "Источник", new BigDecimal("1000.00"));
        Long toId    = createAccount(token, "Цель", new BigDecimal("200.00"));

        createTransfer(token, fromId, toId, new BigDecimal("400.00"));

        assertEquals(0, new BigDecimal("600.00").compareTo(getAccountBalance(token, toId)),
                "To account balance should increase by transfer amount");
    }

    @Test
    void create_updatesBothBalancesAtomically() throws Exception {
        String token = registerAndGetToken("xander");
        Long fromId  = createAccount(token, "Источник", new BigDecimal("500.00"));
        Long toId    = createAccount(token, "Цель", new BigDecimal("100.00"));

        createTransfer(token, fromId, toId, new BigDecimal("150.00"));

        assertEquals(0, new BigDecimal("350.00").compareTo(getAccountBalance(token, fromId)));
        assertEquals(0, new BigDecimal("250.00").compareTo(getAccountBalance(token, toId)));
    }

    @Test
    void delete_restoresBothBalances() throws Exception {
        String token = registerAndGetToken("yara");
        Long fromId  = createAccount(token, "Источник", new BigDecimal("1000.00"));
        Long toId    = createAccount(token, "Цель", new BigDecimal("500.00"));
        Long trId    = createTransfer(token, fromId, toId, new BigDecimal("300.00"));
        // fromId = 700, toId = 800

        mockMvc.perform(delete("/api/transfers/{id}", trId)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());

        assertEquals(0, new BigDecimal("1000.00").compareTo(getAccountBalance(token, fromId)),
                "From account balance should be restored after deletion");
        assertEquals(0, new BigDecimal("500.00").compareTo(getAccountBalance(token, toId)),
                "To account balance should be restored after deletion");
    }
}
