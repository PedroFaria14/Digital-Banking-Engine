package com.finora.banking.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finora.banking.application.port.out.TokenIssuer;
import com.finora.banking.application.port.out.TransactionRepository;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.domain.model.EmailAddress;
import com.finora.banking.domain.model.Money;
import com.finora.banking.domain.model.User;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class BankingIT {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17.11-alpine");

    @DynamicPropertySource
    static void database(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper mapper;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private UserRepository users;
    @Autowired private TokenIssuer tokens;
    @MockitoSpyBean private TransactionRepository journal;
    private String alice;
    private String bob;

    @BeforeEach
    void isolateOnlyTheDisposableDatabase() {
        jdbc.execute("TRUNCATE banking.notifications, banking.transaction_idempotency, banking.transactions, banking.accounts, banking.users RESTART IDENTITY CASCADE");
        // Authentication/password hashing already has its own end-to-end suite. These are artificial banking fixtures.
        alice = tokenFor("alice@example.com");
        bob = tokenFor("bob@example.com");
    }

    @Test
    void createsZeroBalanceAccountsWithServerAssignedOwnersAndUniqueNumbers() throws Exception {
        var first = create(alice);
        var second = create(alice);
        assertThat(first.size()).isEqualTo(5);
        assertThat(first.get("number").asText()).matches("[0-9]{12}").isNotEqualTo(second.get("number").asText());
        assertThat(first.get("balance").decimalValue()).isEqualByComparingTo("0.00");
        assertThat(first.get("status").asText()).isEqualTo("ACTIVE");
        assertThat(first.has("userId")).isFalse();
        assertThat(first.has("version")).isFalse();
        assertThat(jdbc.queryForObject("SELECT user_id FROM banking.accounts WHERE id = ?", Long.class, first.get("id").asLong()))
                .isEqualTo(1L);
        mvc.perform(auth(post("/api/accounts"), alice).contentType(MediaType.APPLICATION_JSON).content("{\"userId\":2,\"balance\":100}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        assertThat(jdbc.queryForObject("SELECT count(*) FROM banking.accounts", Integer.class)).isEqualTo(2);
    }

    @Test
    void listsOnlyOwnAccountsWithStableBoundedPaginationAndIgnoresClientIdentity() throws Exception {
        long first = create(alice).get("id").asLong();
        long second = create(alice).get("id").asLong();
        create(bob);
        mvc.perform(auth(get("/api/accounts").param("page", "0").param("size", "1").param("userId", "2"), alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].id").value(second))
                .andExpect(jsonPath("$.pagination.totalElements").value(2))
                .andExpect(jsonPath("$.pagination.totalPages").value(2));
        mvc.perform(auth(get("/api/accounts").param("page", "1").param("size", "1"), alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(first));
        mvc.perform(auth(get("/api/accounts").param("page", "2").param("size", "1"), alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void protectsSingleAccountQueriesAndDoesNotEchoInvalidPaginationInput() throws Exception {
        long id = create(alice).get("id").asLong();
        mvc.perform(auth(get("/api/accounts/" + id), alice)).andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"));
        mvc.perform(auth(get("/api/accounts/" + id), bob)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED")).andExpect(jsonPath("$.balance").doesNotExist());
        mvc.perform(auth(get("/api/accounts/9999"), alice)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
        mvc.perform(auth(get("/api/accounts/0"), alice)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details[0].field").value("id"));
        String result = mvc.perform(auth(get("/api/accounts").param("page", "private-input-not-to-echo")
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "en"), alice))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details[0].field").value("page"))
                .andReturn().getResponse().getContentAsString();
        assertThat(result).contains("Provide page between").doesNotContain("private-input-not-to-echo");
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "10001", "2147483648"})
    void rejectsUnboundedOrInvalidPageNumbers(String page) throws Exception {
        mvc.perform(auth(get("/api/accounts").param("page", page), alice)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "101", "not-an-integer"})
    void rejectsUnboundedOrInvalidPageSizes(String size) throws Exception {
        mvc.perform(auth(get("/api/accounts").param("size", size), alice)).andExpect(status().isBadRequest());
    }

    @Test
    void requiresAuthenticationForEveryNewEndpoint() throws Exception {
        mvc.perform(post("/api/accounts").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/accounts")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/accounts/1")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/transactions").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void processesTheDocumentedDepositAndWithdrawalExamples() throws Exception {
        long depositAccount = create(alice).get("id").asLong();
        deposit(alice, depositAccount, "100.00");
        operation(alice, UUID.randomUUID(), body("DEPOSIT", null, depositAccount, "50.00"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.sourceAccountId").isEmpty());
        assertBalance(depositAccount, "150.00");
        long withdrawalAccount = create(alice).get("id").asLong();
        deposit(alice, withdrawalAccount, "80.00");
        operation(alice, UUID.randomUUID(), body("WITHDRAWAL", withdrawalAccount, null, "30.00"))
                .andExpect(status().isCreated());
        assertBalance(withdrawalAccount, "50.00");
        assertThat(count("transactions")).isEqualTo(4);
        assertThat(count("transaction_idempotency")).isEqualTo(4);
    }

    @Test
    void transfersAtomicallyToAnotherCustomerWithoutReturningTheirBalance() throws Exception {
        long source = create(alice).get("id").asLong();
        long destination = create(bob).get("id").asLong();
        deposit(alice, source, "100.00");
        deposit(bob, destination, "20.00");
        String response = operation(alice, UUID.randomUUID(), body("TRANSFER", source, destination, "50.00"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.type").value("TRANSFER"))
                .andExpect(jsonPath("$.destinationBalance").doesNotExist()).andReturn().getResponse().getContentAsString();
        assertThat(mapper.readTree(response).size()).isEqualTo(7);
        assertBalance(source, "50.00");
        assertBalance(destination, "70.00");
        assertThat(count("transactions")).isEqualTo(3);
        assertThat(count("notifications")).isEqualTo(4);
    }

    @Test
    void rejectsAllAttemptsToOperateOnOtherCustomersAccounts() throws Exception {
        long aliceAccount = create(alice).get("id").asLong();
        long bobAccount = create(bob).get("id").asLong();
        deposit(bob, bobAccount, "100.00");
        for (var request : List.of(body("DEPOSIT", null, bobAccount, "10.00"),
                body("WITHDRAWAL", bobAccount, null, "10.00"), body("TRANSFER", bobAccount, aliceAccount, "10.00"))) {
            operation(alice, UUID.randomUUID(), request).andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        }
        assertBalance(bobAccount, "100.00");
        assertBalance(aliceAccount, "0.00");
        assertThat(count("transactions")).isEqualTo(1);
        assertThat(count("transaction_idempotency")).isEqualTo(1);
    }

    @Test
    void rejectsInsufficientFundsAndAllowsTheSameKeyAfterAFailedAttempt() throws Exception {
        long id = create(alice).get("id").asLong();
        UUID key = UUID.randomUUID();
        operation(alice, key, body("WITHDRAWAL", id, null, "30.00")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ACCOUNT_INSUFFICIENT_FUNDS"));
        assertThat(count("transactions")).isZero();
        assertThat(count("transaction_idempotency")).isZero();
        deposit(alice, id, "80.00");
        operation(alice, key, body("WITHDRAWAL", id, null, "30.00")).andExpect(status().isCreated());
        assertBalance(id, "50.00");
    }

    @Test
    void rejectsInactiveOrMissingAccountsWithoutWritingAJournal() throws Exception {
        long source = create(alice).get("id").asLong();
        long destination = create(bob).get("id").asLong();
        deposit(alice, source, "100.00");
        jdbc.update("UPDATE banking.accounts SET status = 'INACTIVE' WHERE id = ?", destination);
        operation(alice, UUID.randomUUID(), body("TRANSFER", source, destination, "10.00"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_INACTIVE"));
        operation(alice, UUID.randomUUID(), body("TRANSFER", source, 9999L, "10.00"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
        assertBalance(source, "100.00");
        assertThat(count("transactions")).isEqualTo(1);
    }

    @Test
    void rejectsBalanceOverflowWithoutDebitingTheSource() throws Exception {
        long source = create(alice).get("id").asLong();
        long destination = create(bob).get("id").asLong();
        deposit(alice, source, "100.00");
        jdbc.update("UPDATE banking.accounts SET balance = ? WHERE id = ?", Money.MAXIMUM, destination);
        operation(alice, UUID.randomUUID(), body("TRANSFER", source, destination, "0.01"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ACCOUNT_BALANCE_LIMIT_EXCEEDED"));
        assertBalance(source, "100.00");
        assertBalance(destination, Money.MAXIMUM.toPlainString());
        assertThat(count("transactions")).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1.00", "1.001", "1.000", "100000000000000000.00"})
    void rejectsInvalidAmountsWithoutRoundingOrPersisting(String amount) throws Exception {
        long id = create(alice).get("id").asLong();
        operation(alice, UUID.randomUUID(), body("DEPOSIT", null, id, amount))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details[0].field").value("amount"));
        assertBalance(id, "0.00");
        assertThat(count("transactions")).isZero();
    }

    @Test
    void rejectsInvalidShapesTypesAndNumericCoercions() throws Exception {
        long id = create(alice).get("id").asLong();
        for (var invalid : List.of(body("TRANSFER", id, id, "1.00"), body("DEPOSIT", id, id, "1.00"),
                body("WITHDRAWAL", id, id, "1.00"), body("INVALID", null, id, "1.00"))) {
            operation(alice, UUID.randomUUID(), invalid).andExpect(status().isBadRequest());
        }
        for (String raw : List.of(
                "{\"type\":\"DEPOSIT\",\"destinationAccountId\":" + id + ",\"amount\":\"1.00\"}",
                "{\"type\":\"DEPOSIT\",\"destinationAccountId\":1.1,\"amount\":1.00}",
                "{\"type\":0,\"destinationAccountId\":" + id + ",\"amount\":1.00}")) {
            mvc.perform(auth(post("/api/transactions"), alice).header("Idempotency-Key", UUID.randomUUID())
                            .contentType(MediaType.APPLICATION_JSON).content(raw)).andExpect(status().isBadRequest());
        }
        assertThat(count("transactions")).isZero();
    }

    @Test
    void requiresACanonicalUuidIdempotencyHeader() throws Exception {
        long id = create(alice).get("id").asLong();
        byte[] content = mapper.writeValueAsBytes(body("DEPOSIT", null, id, "10.00"));
        mvc.perform(auth(post("/api/transactions"), alice).contentType(MediaType.APPLICATION_JSON).content(content))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details[0].field").value("idempotencyKey"));
        mvc.perform(auth(post("/api/transactions"), alice).header("Idempotency-Key", "1-1-1-1-1")
                        .contentType(MediaType.APPLICATION_JSON).content(content)).andExpect(status().isBadRequest());
    }

    @Test
    void replaysACompletedOperationAndRejectsAChangedPayload() throws Exception {
        long id = create(alice).get("id").asLong();
        UUID key = UUID.randomUUID();
        String first = operation(alice, key, body("DEPOSIT", null, id, "10.00")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String replay = operation(alice, key, body("DEPOSIT", null, id, "10.0")).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        assertThat(replay).isEqualTo(first);
        operation(alice, key, body("DEPOSIT", null, id, "20.00")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REUSED"));
        assertBalance(id, "10.00");
        assertThat(count("transactions")).isEqualTo(1);
        assertThat(count("transaction_idempotency")).isEqualTo(1);
    }

    @Test
    void scopesIdempotencyKeysByAuthenticatedUser() throws Exception {
        long first = create(alice).get("id").asLong();
        long second = create(bob).get("id").asLong();
        UUID key = UUID.randomUUID();
        operation(alice, key, body("DEPOSIT", null, first, "10.00")).andExpect(status().isCreated());
        operation(bob, key, body("DEPOSIT", null, second, "20.00")).andExpect(status().isCreated());
        assertBalance(first, "10.00");
        assertBalance(second, "20.00");
        assertThat(count("transaction_idempotency")).isEqualTo(2);
    }

    @Test
    void concurrentlyRepeatingTheSameKeyMovesMoneyOnlyOnce() throws Exception {
        long id = create(alice).get("id").asLong();
        UUID key = UUID.randomUUID();
        Callable<String> call = () -> operation(alice, key, body("DEPOSIT", null, id, "10.00"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        var responses = concurrently(call, call);
        assertThat(responses.getFirst()).isEqualTo(responses.getLast());
        assertBalance(id, "10.00");
        assertThat(count("transactions")).isEqualTo(1);
    }

    @Test
    void concurrentWithdrawalsNeverProduceANegativeBalance() throws Exception {
        long id = create(alice).get("id").asLong();
        deposit(alice, id, "100.00");
        Callable<Integer> call = () -> operation(alice, UUID.randomUUID(), body("WITHDRAWAL", id, null, "80.00"))
                .andReturn().getResponse().getStatus();
        assertThat(concurrently(call, call)).containsExactlyInAnyOrder(201, 409);
        assertBalance(id, "20.00");
        assertThat(count("transactions")).isEqualTo(2);
    }

    @Test
    void oppositeTransfersUseConsistentLocksAndConserveTheCombinedBalance() throws Exception {
        long first = create(alice).get("id").asLong();
        long second = create(bob).get("id").asLong();
        deposit(alice, first, "100.00");
        deposit(bob, second, "100.00");
        Callable<Integer> outgoing = () -> operation(alice, UUID.randomUUID(), body("TRANSFER", first, second, "50.00"))
                .andReturn().getResponse().getStatus();
        Callable<Integer> incoming = () -> operation(bob, UUID.randomUUID(), body("TRANSFER", second, first, "70.00"))
                .andReturn().getResponse().getStatus();
        assertThat(concurrently(outgoing, incoming)).containsExactly(201, 201);
        assertBalance(first, "120.00");
        assertBalance(second, "80.00");
    }

    @Test
    void rollsBackBothBalancesVersionsJournalAndKeyIfJournalPersistenceFails() throws Exception {
        long source = create(alice).get("id").asLong();
        long destination = create(bob).get("id").asLong();
        deposit(alice, source, "100.00");
        deposit(bob, destination, "20.00");
        UUID key = UUID.randomUUID();
        doThrow(new IllegalStateException("Simulated journal failure")).when(journal).append(any());
        operation(alice, key, body("TRANSFER", source, destination, "50.00"))
                .andExpect(status().isInternalServerError()).andExpect(jsonPath("$.code").value("INTERNAL_ERROR"));
        assertBalance(source, "100.00");
        assertBalance(destination, "20.00");
        assertThat(jdbc.queryForObject("SELECT sum(version) FROM banking.accounts", Long.class)).isEqualTo(2L);
        assertThat(count("transactions")).isEqualTo(2);
        assertThat(count("transaction_idempotency")).isEqualTo(2);
        doCallRealMethod().when(journal).append(any());
        operation(alice, key, body("TRANSFER", source, destination, "50.00")).andExpect(status().isCreated());
        assertBalance(source, "50.00");
        assertBalance(destination, "70.00");
    }

    @Test
    void upgradesV2WithoutChangingExistingAccountsOrReusingTheirNumbers() {
        jdbc.execute("CREATE DATABASE banking_upgrade_test");
        String url = POSTGRES.getJdbcUrl().replace("/test", "/banking_upgrade_test");
        var upgrade = new JdbcTemplate(new DriverManagerDataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword()));
        Flyway.configure().dataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword()).target("2").load().migrate();
        upgrade.update("INSERT INTO banking.users(name,email,password_hash,role,created_at) VALUES ('Fixture','fixture@example.com','encoded','CUSTOMER',now())");
        upgrade.update("INSERT INTO banking.accounts(user_id,number,balance,status,version,created_at) VALUES (1,'100000000050',30.00,'ACTIVE',0,now())");
        Flyway.configure().dataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword()).load().migrate();
        assertThat(upgrade.queryForObject("SELECT balance FROM banking.accounts", BigDecimal.class)).isEqualByComparingTo("30.00");
        assertThat(upgrade.queryForObject("SELECT number FROM banking.accounts", String.class)).isEqualTo("100000000050");
        assertThat(upgrade.queryForObject("SELECT nextval('banking.account_number_seq')", Long.class)).isEqualTo(100000000051L);
    }

    private String tokenFor(String email) {
        User user = users.save(User.register("Test customer", new EmailAddress(email), "encoded-banking-fixture", Instant.EPOCH));
        return tokens.issue(user.id()).value();
    }

    private JsonNode create(String token) throws Exception {
        String body = mvc.perform(auth(post("/api/accounts"), token).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated()).andExpect(header().exists(HttpHeaders.LOCATION))
                .andReturn().getResponse().getContentAsString();
        return mapper.readTree(body);
    }

    private void deposit(String token, long id, String amount) throws Exception {
        operation(token, UUID.randomUUID(), body("DEPOSIT", null, id, amount)).andExpect(status().isCreated());
    }

    private ResultActions operation(String token, UUID key, Map<String, Object> body) throws Exception {
        return mvc.perform(auth(post("/api/transactions"), token).header("Idempotency-Key", key.toString())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(body)));
    }

    private Map<String, Object> body(String type, Long source, Long destination, String amount) {
        var body = new HashMap<String, Object>();
        body.put("type", type);
        body.put("sourceAccountId", source);
        body.put("destinationAccountId", destination);
        body.put("amount", new BigDecimal(amount));
        return body;
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private void assertBalance(long id, String expected) {
        assertThat(jdbc.queryForObject("SELECT balance FROM banking.accounts WHERE id = ?", BigDecimal.class, id))
                .isEqualByComparingTo(expected);
    }

    private int count(String table) {
        // Only fixed table names from this test class are passed; no request input reaches this helper.
        return jdbc.queryForObject("SELECT count(*) FROM banking." + table, Integer.class);
    }

    private <T> List<T> concurrently(Callable<T> first, Callable<T> second) throws Exception {
        var start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var one = executor.submit(() -> { if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out"); return first.call(); });
            var two = executor.submit(() -> { if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out"); return second.call(); });
            start.countDown();
            return List.of(one.get(15, TimeUnit.SECONDS), two.get(15, TimeUnit.SECONDS));
        }
    }
}
