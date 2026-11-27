package com.finora.banking.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finora.banking.application.port.out.NotificationRepository;
import com.finora.banking.application.port.out.TokenIssuer;
import com.finora.banking.application.port.out.TransactionEventPublisher;
import com.finora.banking.application.port.out.TransactionRepository;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.domain.event.TransactionCompleted;
import com.finora.banking.domain.model.BankTransaction;
import com.finora.banking.domain.model.EmailAddress;
import com.finora.banking.domain.model.Money;
import com.finora.banking.domain.model.TransactionType;
import com.finora.banking.domain.model.User;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers
class StatementNotificationsIT {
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
    @Autowired private TransactionEventPublisher events;
    @Autowired private TransactionRepository transactions;
    @Autowired private PlatformTransactionManager transactionManager;
    @MockitoSpyBean private NotificationRepository notifications;
    private String alice;
    private String bob;

    @BeforeEach
    void isolateDisposableFixtures() {
        jdbc.execute("TRUNCATE banking.notifications, banking.transaction_idempotency, banking.transactions, banking.accounts, banking.users RESTART IDENTITY CASCADE");
        alice = fixtureToken("alice@example.com");
        bob = fixtureToken("bob@example.com");
    }

    @Test
    void statementIncludesIncomingAndOutgoingOperationsButNotUnrelatedAccounts() throws Exception {
        long source = account(alice);
        long destination = account(bob);
        long unrelated = account(bob);
        operation(alice, UUID.randomUUID(), "DEPOSIT", null, source, "100.00");
        operation(alice, UUID.randomUUID(), "WITHDRAWAL", source, null, "10.00");
        var transfer = operation(alice, UUID.randomUUID(), "TRANSFER", source, destination, "25.00");
        operation(bob, UUID.randomUUID(), "DEPOSIT", null, unrelated, "40.00");
        mvc.perform(auth(get(statement(source)), alice)).andExpect(status().isOk())
                .andExpect(jsonPath("$.pagination.totalElements").value(3))
                .andExpect(jsonPath("$.data[0].id").value(transfer.get("id").asLong()));
        mvc.perform(auth(get(statement(destination)), bob)).andExpect(status().isOk())
                .andExpect(jsonPath("$.pagination.totalElements").value(1))
                .andExpect(jsonPath("$.data[0].type").value("TRANSFER"));
        mvc.perform(auth(get(statement(source)), bob)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ACCESS_DENIED")).andExpect(jsonPath("$.data").doesNotExist());
        mvc.perform(auth(get(statement(9999)), alice)).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ACCOUNT_NOT_FOUND"));
    }

    @Test
    void statementFiltersHalfOpenPeriodsTypesOffsetsAndStableTieBreaking() throws Exception {
        long source = account(alice);
        long destination = account(bob);
        var deposit = operation(alice, UUID.randomUUID(), "DEPOSIT", null, source, "100.00");
        var withdrawal = operation(alice, UUID.randomUUID(), "WITHDRAWAL", source, null, "10.00");
        var transfer = operation(alice, UUID.randomUUID(), "TRANSFER", source, destination, "25.00");
        setTime(deposit, "2026-11-27T10:00:00Z");
        setTime(withdrawal, "2026-11-27T11:00:00Z");
        setTime(transfer, "2026-11-27T11:00:00Z");
        mvc.perform(auth(get(statement(source)).param("from", "2026-11-27T10:00:00Z").param("to", "2026-11-27T11:00:00Z"), alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.pagination.totalElements").value(1))
                .andExpect(jsonPath("$.data[0].type").value("DEPOSIT"));
        mvc.perform(auth(get(statement(source)).param("from", "2026-11-27T12:00:00+01:00")
                        .param("to", "2026-11-27T13:00:00+01:00").param("size", "1"), alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.pagination.totalElements").value(2))
                .andExpect(jsonPath("$.pagination.totalPages").value(2))
                .andExpect(jsonPath("$.data[0].id").value(transfer.get("id").asLong()));
        mvc.perform(auth(get(statement(source)).param("from", "2026-11-27T11:00:00Z").param("size", "1").param("page", "1"), alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data[0].id").value(withdrawal.get("id").asLong()));
        mvc.perform(auth(get(statement(source)).param("type", "TRANSFER"), alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.pagination.totalElements").value(1));
        mvc.perform(auth(get(statement(source)).param("type", "DEPOSIT").param("from", "2026-11-27T11:00:00Z"), alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(0));
        mvc.perform(auth(get(statement(source)).param("page", "10").param("size", "1"), alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(0));
    }

    @ParameterizedTest
    @ValueSource(strings = {"private-input-not-to-echo", "2026-11-27", "2026-11-27T12:00:00.000000001Z", "+10000-01-01T00:00:00Z"})
    void rejectsInvalidOrUnrepresentablePeriodBoundsWithoutEchoingThem(String from) throws Exception {
        long id = account(alice);
        var result = mvc.perform(auth(get(statement(id)).param("from", from).header(HttpHeaders.ACCEPT_LANGUAGE, "en"), alice))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details[0].field").value("from"))
                .andReturn().getResponse();
        assertThat(mapper.readTree(result.getContentAsByteArray()).get("details").get(0).get("message").asText())
                .contains("timezone-aware").doesNotContain(from);
    }

    @Test
    void rejectsReversedEqualRangesUnknownTypesAndInvalidPagination() throws Exception {
        long id = account(alice);
        mvc.perform(auth(get(statement(id)).param("from", "2026-11-28T00:00:00Z").param("to", "2026-11-27T00:00:00Z"), alice))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details[0].field").value("to"));
        mvc.perform(auth(get(statement(id)).param("from", "2026-11-27T00:00:00Z").param("to", "2026-11-27T00:00:00Z"), alice))
                .andExpect(status().isBadRequest());
        mvc.perform(auth(get(statement(id)).param("type", "private-type-not-to-echo").header(HttpHeaders.ACCEPT_LANGUAGE, "en"), alice))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.details[0].field").value("type"))
                .andExpect(jsonPath("$.details[0].message").value("Provide a valid transaction type."));
        mvc.perform(auth(get(statement(id)).param("size", "101"), alice)).andExpect(status().isBadRequest());
        mvc.perform(auth(get(statement(id)).param("page", "-1"), alice)).andExpect(status().isBadRequest());
    }

    @Test
    void deliversOneNotificationPerParticipantAndLocalizesMessagesAtReadTime() throws Exception {
        long source = account(alice);
        long destination = account(bob);
        operation(alice, UUID.randomUUID(), "DEPOSIT", null, source, "100.00");
        operation(alice, UUID.randomUUID(), "WITHDRAWAL", source, null, "10.00");
        var transfer = operation(alice, UUID.randomUUID(), "TRANSFER", source, destination, "25.00");
        var alicePage = list(alice, "en");
        assertThat(alicePage.get("pagination").get("totalElements").asInt()).isEqualTo(3);
        assertThat(alicePage.get("data").get(0).get("transactionId").asLong()).isEqualTo(transfer.get("id").asLong());
        assertThat(alicePage.get("data").get(0).get("message").asText()).isEqualTo("Transfer completed.");
        assertThat(alicePage.get("data").get(1).get("message").asText()).isEqualTo("Withdrawal completed.");
        assertThat(alicePage.get("data").get(2).get("message").asText()).isEqualTo("Deposit completed.");
        assertThat(alicePage.get("data").get(0).size()).isEqualTo(5);
        assertThat(alicePage.get("data").get(0).has("userId")).isFalse();
        assertThat(alicePage.get("data").get(0).get("readAt").isNull()).isTrue();
        var bobPage = list(bob, "pt-BR");
        assertThat(bobPage.get("pagination").get("totalElements").asInt()).isEqualTo(1);
        assertThat(bobPage.get("data").get(0).get("message").asText()).isEqualTo("Transferência concluída.");
        mvc.perform(auth(get("/api/notifications").param("userId", "2").param("size", "1"), alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.pagination.totalElements").value(3));
        mvc.perform(auth(get("/api/notifications").param("page", "5"), bob))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void ownAccountTransferNotifiesTheOwnerOnceAndAppearsOnceInEachAccountStatement() throws Exception {
        long first = account(alice);
        long second = account(alice);
        operation(alice, UUID.randomUUID(), "DEPOSIT", null, first, "100.00");
        operation(alice, UUID.randomUUID(), "TRANSFER", first, second, "10.00");
        assertThat(notificationCount()).isEqualTo(2);
        assertThat(list(bob, "en").get("data").size()).isZero();
        mvc.perform(auth(get(statement(first)).param("type", "TRANSFER"), alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1));
        mvc.perform(auth(get(statement(second)).param("type", "TRANSFER"), alice))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.length()").value(1));
    }

    @Test
    void readIsOwnedIdempotentAndDoesNotAcceptClientTimestamps() throws Exception {
        long id = account(alice);
        operation(alice, UUID.randomUUID(), "DEPOSIT", null, id, "100.00");
        long notificationId = list(alice, "en").get("data").get(0).get("id").asLong();
        mvc.perform(auth(patch(readPath(notificationId)), bob).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
        mvc.perform(auth(patch(readPath(notificationId)), alice).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"readAt\":\"2026-01-01T00:00:00Z\"}"))
                .andExpect(status().isBadRequest());
        var first = read(alice, notificationId);
        var second = read(alice, notificationId);
        assertThat(first.get("readAt").isTextual()).isTrue();
        assertThat(second).isEqualTo(first);
        mvc.perform(auth(patch(readPath(9999)), alice).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("NOTIFICATION_NOT_FOUND"));
        mvc.perform(auth(patch(readPath(0)), alice).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(auth(get("/api/notifications").param("size", "101"), alice)).andExpect(status().isBadRequest());
    }

    @Test
    void concurrentReadRequestsPreserveTheSameFirstTimestamp() throws Exception {
        long id = account(alice);
        operation(alice, UUID.randomUUID(), "DEPOSIT", null, id, "10.00");
        long notificationId = list(alice, "en").get("data").get(0).get("id").asLong();
        var start = new CountDownLatch(1);
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> { if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out"); return read(alice, notificationId); });
            var second = executor.submit(() -> { if (!start.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out"); return read(alice, notificationId); });
            start.countDown();
            var one = first.get(10, TimeUnit.SECONDS);
            var two = second.get(10, TimeUnit.SECONDS);
            assertThat(two.get("readAt")).isEqualTo(one.get("readAt"));
            assertThat(read(alice, notificationId).get("readAt")).isEqualTo(one.get("readAt"));
        }
    }

    @Test
    void duplicateEventsAndFinancialReplayDoNotDuplicateOrResetReadNotifications() throws Exception {
        long id = account(alice);
        UUID key = UUID.randomUUID();
        var receipt = operation(alice, key, "DEPOSIT", null, id, "10.00");
        long notificationId = list(alice, "en").get("data").get(0).get("id").asLong();
        var alreadyRead = read(alice, notificationId);
        var event = new TransactionCompleted(receipt.get("id").asLong(), TransactionType.DEPOSIT, List.of(1L, 1L));
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> events.publish(event));
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> events.publish(event));
        operation(alice, key, "DEPOSIT", null, id, "10.0");
        assertThat(notificationCount()).isEqualTo(1);
        assertThat(read(alice, notificationId)).isEqualTo(alreadyRead);
        assertThat(jdbc.queryForObject("SELECT balance FROM banking.accounts WHERE id = ?", BigDecimal.class, id)).isEqualByComparingTo("10.00");
    }

    @Test
    void observerPersistsOnlyAfterCommitAndNotAfterRollback() throws Exception {
        long id = account(alice);
        var unitOfWork = new TransactionTemplate(transactionManager);
        unitOfWork.executeWithoutResult(status -> {
            var transaction = transactions.append(BankTransaction.completed(TransactionType.DEPOSIT, null, id, money("1.00"), Instant.EPOCH));
            events.publish(new TransactionCompleted(transaction.id(), transaction.type(), List.of(1L)));
            assertThat(notificationCount()).isZero();
            status.setRollbackOnly();
        });
        assertThat(notificationCount()).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM banking.transactions", Integer.class)).isZero();
        unitOfWork.executeWithoutResult(status -> {
            var transaction = transactions.append(BankTransaction.completed(TransactionType.DEPOSIT, null, id, money("1.00"), Instant.EPOCH));
            events.publish(new TransactionCompleted(transaction.id(), transaction.type(), List.of(1L)));
            assertThat(notificationCount()).isZero();
        });
        assertThat(notificationCount()).isEqualTo(1);
        assertThatThrownBy(() -> events.publish(new TransactionCompleted(1L, TransactionType.DEPOSIT, List.of(1L))))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void deliveryFailureDoesNotUndoCommittedMoneyOrTurnItsResponseIntoFailure() throws Exception {
        long id = account(alice);
        doThrow(new DataAccessResourceFailureException("sensitive-notification-error-not-to-log")).when(notifications).createIfAbsent(any());
        UUID key = UUID.randomUUID();
        var receipt = operation(alice, key, "DEPOSIT", null, id, "100.00");
        assertThat(notificationCount()).isZero();
        assertThat(jdbc.queryForObject("SELECT balance FROM banking.accounts WHERE id = ?", BigDecimal.class, id)).isEqualByComparingTo("100.00");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM banking.transaction_idempotency", Integer.class)).isEqualTo(1);
        operation(alice, key, "DEPOSIT", null, id, "100.00");
        assertThat(notificationCount()).isZero();
        doCallRealMethod().when(notifications).createIfAbsent(any());
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> events.publish(
                new TransactionCompleted(receipt.get("id").asLong(), TransactionType.DEPOSIT, List.of(1L))));
        assertThat(notificationCount()).isEqualTo(1);
    }

    @Test
    void rollsBackTheWholeNotificationBatchIfTheSecondRecipientFails() throws Exception {
        long source = account(alice);
        long destination = account(bob);
        operation(alice, UUID.randomUUID(), "DEPOSIT", null, source, "100.00");
        doAnswer(invocation -> {
            com.finora.banking.domain.model.Notification notification = invocation.getArgument(0);
            if (notification.userId() == 2L) throw new DataAccessResourceFailureException("Simulated second-recipient failure");
            invocation.callRealMethod();
            return null;
        }).when(notifications).createIfAbsent(any());
        operation(alice, UUID.randomUUID(), "TRANSFER", source, destination, "10.00");
        assertThat(notificationCount()).isEqualTo(1); // Only the earlier deposit notification survives.
        assertThat(jdbc.queryForObject("SELECT balance FROM banking.accounts WHERE id = ?", BigDecimal.class, source)).isEqualByComparingTo("90.00");
        assertThat(jdbc.queryForObject("SELECT balance FROM banking.accounts WHERE id = ?", BigDecimal.class, destination)).isEqualByComparingTo("10.00");
        assertThat(jdbc.queryForObject("SELECT count(*) FROM banking.transactions", Integer.class)).isEqualTo(2);
    }

    @Test
    void supportsLegacyTextAndKeepsReadTimeAtOrAfterCreationDespiteClockCorrections() throws Exception {
        long id = account(alice);
        operation(alice, UUID.randomUUID(), "DEPOSIT", null, id, "10.00");
        long notificationId = list(alice, "en").get("data").get(0).get("id").asLong();
        var future = Instant.parse("2099-01-01T00:00:00Z");
        jdbc.update("UPDATE banking.notifications SET message = ?, created_at = ? WHERE id = ?", "Legacy fixture", Timestamp.from(future), notificationId);
        var result = read(alice, notificationId);
        assertThat(result.get("message").asText()).isEqualTo("Legacy fixture");
        assertThat(Instant.parse(result.get("readAt").asText())).isEqualTo(future);
    }

    @Test
    void allNewRoutesRequireAuthentication() throws Exception {
        mvc.perform(get(statement(1))).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
        mvc.perform(patch(readPath(1)).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    private String fixtureToken(String email) {
        User user = users.save(User.register("Fixture", new EmailAddress(email), "encoded-fixture", Instant.EPOCH));
        return tokens.issue(user.id()).value();
    }

    private long account(String token) throws Exception {
        return json(mvc.perform(auth(post("/api/accounts"), token).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated())).get("id").asLong();
    }

    private JsonNode operation(String token, UUID key, String type, Long source, Long destination, String amount) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("type", type);
        body.put("sourceAccountId", source);
        body.put("destinationAccountId", destination);
        body.put("amount", new BigDecimal(amount));
        return json(mvc.perform(auth(post("/api/transactions"), token).header("Idempotency-Key", key.toString())
                .contentType(MediaType.APPLICATION_JSON).content(mapper.writeValueAsBytes(body))).andExpect(status().isCreated()));
    }

    private JsonNode list(String token, String locale) throws Exception {
        return json(mvc.perform(auth(get("/api/notifications").header(HttpHeaders.ACCEPT_LANGUAGE, locale), token))
                .andExpect(status().isOk()).andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store")));
    }

    private JsonNode read(String token, long id) throws Exception {
        return json(mvc.perform(auth(patch(readPath(id)).header(HttpHeaders.ACCEPT_LANGUAGE, "en"), token)
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isOk()));
    }

    private JsonNode json(ResultActions response) throws Exception {
        return mapper.readTree(response.andReturn().getResponse().getContentAsByteArray());
    }

    private void setTime(JsonNode transaction, String time) {
        jdbc.update("UPDATE banking.transactions SET occurred_at = ? WHERE id = ?", Timestamp.from(Instant.parse(time)), transaction.get("id").asLong());
    }

    private MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private String statement(long id) { return "/api/accounts/" + id + "/transactions"; }
    private String readPath(long id) { return "/api/notifications/" + id + "/read"; }
    private int notificationCount() { return jdbc.queryForObject("SELECT count(*) FROM banking.notifications", Integer.class); }
    private Money money(String amount) { return new Money(new BigDecimal(amount)); }
}
