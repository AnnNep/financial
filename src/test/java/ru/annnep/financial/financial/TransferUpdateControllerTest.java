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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@Import(TestcontainersConfiguration.class)
class TransferUpdateControllerTest {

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

    // ── update: happy path ────────────────────────────────────────────────────

    @Test
    void update_changeAmount_adjustsBalancesCorrectly() throws Exception {
        String token = registerAndGetToken("alice");
        Long fromId  = createAccount(token, "Источник", new BigDecimal("1000.00"));
        Long toId    = createAccount(token, "Цель", new BigDecimal("500.00"));
        Long trId    = createTransfer(token, fromId, toId, new BigDecimal("200.00"));
        // fromId = 800, toId = 700

        TransferRequest update = new TransferRequest();
        update.setFromAccountId(fromId);
        update.setToAccountId(toId);
        update.setAmount(new BigDecimal("350.00"));

        mockMvc.perform(put("/api/transfers/{id}", trId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.amount").value(350.00))
                .andExpect(jsonPath("$.fromAccountId").value(fromId))
                .andExpect(jsonPath("$.toAccountId").value(toId));

        // fromId: 1000 - 350 = 650; toId: 500 + 350 = 850
        assertEquals(0, new BigDecimal("650.00").compareTo(getAccountBalance(token, fromId)));
        assertEquals(0, new BigDecimal("850.00").compareTo(getAccountBalance(token, toId)));
    }

    @Test
    void update_changeAccounts_recalculatesAllBalances() throws Exception {
        String token   = registerAndGetToken("bob");
        Long account1  = createAccount(token, "Счёт 1", new BigDecimal("1000.00"));
        Long account2  = createAccount(token, "Счёт 2", new BigDecimal("1000.00"));
        Long account3  = createAccount(token, "Счёт 3", new BigDecimal("1000.00"));
        Long trId      = createTransfer(token, account1, account2, new BigDecimal("300.00"));
        // account1=700, account2=1300, account3=1000

        TransferRequest update = new TransferRequest();
        update.setFromAccountId(account1);
        update.setToAccountId(account3);
        update.setAmount(new BigDecimal("100.00"));

        mockMvc.perform(put("/api/transfers/{id}", trId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());

        // account1: 1000 - 100 = 900; account2: restored to 1000; account3: 1000 + 100 = 1100
        assertEquals(0, new BigDecimal("900.00").compareTo(getAccountBalance(token, account1)));
        assertEquals(0, new BigDecimal("1000.00").compareTo(getAccountBalance(token, account2)));
        assertEquals(0, new BigDecimal("1100.00").compareTo(getAccountBalance(token, account3)));
    }

    @Test
    void update_changeComment_updatesComment() throws Exception {
        String token = registerAndGetToken("carol");
        Long fromId  = createAccount(token, "Карта", new BigDecimal("1000.00"));
        Long toId    = createAccount(token, "Наличные", new BigDecimal("0.00"));
        Long trId    = createTransfer(token, fromId, toId, new BigDecimal("100.00"));

        TransferRequest update = new TransferRequest();
        update.setFromAccountId(fromId);
        update.setToAccountId(toId);
        update.setAmount(new BigDecimal("100.00"));
        update.setComment("Обновлённый комментарий");

        mockMvc.perform(put("/api/transfers/{id}", trId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comment").value("Обновлённый комментарий"));
    }

    @Test
    void update_withExplicitDate_savesNewDate() throws Exception {
        String token = registerAndGetToken("dave");
        Long fromId  = createAccount(token, "Карта", new BigDecimal("1000.00"));
        Long toId    = createAccount(token, "Наличные", new BigDecimal("0.00"));
        Long trId    = createTransfer(token, fromId, toId, new BigDecimal("100.00"));

        TransferRequest update = new TransferRequest();
        update.setFromAccountId(fromId);
        update.setToAccountId(toId);
        update.setAmount(new BigDecimal("100.00"));
        update.setDate(LocalDateTime.of(2025, 1, 15, 10, 30, 0));

        mockMvc.perform(put("/api/transfers/{id}", trId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.date").value("2025-01-15T10:30:00"));
    }

    // ── update: validation ────────────────────────────────────────────────────

    @Test
    void update_insufficientFunds_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("eve");
        Long fromId  = createAccount(token, "Карта", new BigDecimal("100.00"));
        Long toId    = createAccount(token, "Наличные", new BigDecimal("0.00"));
        Long trId    = createTransfer(token, fromId, toId, new BigDecimal("50.00"));
        // fromId now = 50

        TransferRequest update = new TransferRequest();
        update.setFromAccountId(fromId);
        update.setToAccountId(toId);
        update.setAmount(new BigDecimal("500.00")); // exceeds balance after rollback: 100

        mockMvc.perform(put("/api/transfers/{id}", trId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());

        // Balances must be unchanged after failed update: fromId=50, toId=50
        assertEquals(0, new BigDecimal("50.00").compareTo(getAccountBalance(token, fromId)));
        assertEquals(0, new BigDecimal("50.00").compareTo(getAccountBalance(token, toId)));
    }

    @Test
    void update_sameFromAndToAccount_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("frank");
        Long fromId  = createAccount(token, "Счёт", new BigDecimal("1000.00"));
        Long toId    = createAccount(token, "Другой", new BigDecimal("0.00"));
        Long trId    = createTransfer(token, fromId, toId, new BigDecimal("100.00"));

        TransferRequest update = new TransferRequest();
        update.setFromAccountId(fromId);
        update.setToAccountId(fromId);
        update.setAmount(new BigDecimal("100.00"));

        mockMvc.perform(put("/api/transfers/{id}", trId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    @Test
    void update_zeroAmount_returnsBadRequest() throws Exception {
        String token = registerAndGetToken("grace");
        Long fromId  = createAccount(token, "Счёт 1", new BigDecimal("1000.00"));
        Long toId    = createAccount(token, "Счёт 2", new BigDecimal("0.00"));
        Long trId    = createTransfer(token, fromId, toId, new BigDecimal("100.00"));

        TransferRequest update = new TransferRequest();
        update.setFromAccountId(fromId);
        update.setToAccountId(toId);
        update.setAmount(BigDecimal.ZERO);

        mockMvc.perform(put("/api/transfers/{id}", trId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest());
    }

    // ── update: security ──────────────────────────────────────────────────────

    @Test
    void update_anotherUsersTransfer_returnsNotFound() throws Exception {
        String token1 = registerAndGetToken("henry");
        String token2 = registerAndGetToken("iris");
        Long fromId   = createAccount(token1, "Henry счёт 1", new BigDecimal("1000.00"));
        Long toId     = createAccount(token1, "Henry счёт 2", new BigDecimal("0.00"));
        Long trId     = createTransfer(token1, fromId, toId, new BigDecimal("100.00"));

        Long account2 = createAccount(token2, "Iris счёт", new BigDecimal("1000.00"));
        Long target2  = createAccount(token2, "Iris цель", new BigDecimal("0.00"));

        TransferRequest update = new TransferRequest();
        update.setFromAccountId(account2);
        update.setToAccountId(target2);
        update.setAmount(new BigDecimal("100.00"));

        mockMvc.perform(put("/api/transfers/{id}", trId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update))
                        .header("Authorization", "Bearer " + token2))
                .andExpect(status().isNotFound());
    }

    @Test
    void update_nonExistentTransfer_returnsNotFound() throws Exception {
        String token = registerAndGetToken("jack");
        Long fromId  = createAccount(token, "Счёт 1", new BigDecimal("1000.00"));
        Long toId    = createAccount(token, "Счёт 2", new BigDecimal("0.00"));

        TransferRequest update = new TransferRequest();
        update.setFromAccountId(fromId);
        update.setToAccountId(toId);
        update.setAmount(new BigDecimal("100.00"));

        mockMvc.perform(put("/api/transfers/{id}", 999999L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(update))
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }

    @Test
    void update_withoutAuth_returnsUnauthorized() throws Exception {
        mockMvc.perform(put("/api/transfers/{id}", 1L)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
