package com.finora.banking.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finora.banking.application.port.out.AccountRepository;
import com.finora.banking.application.port.out.NotificationRepository;
import com.finora.banking.application.port.out.TransactionRepository;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.domain.exception.InsufficientFundsException;
import com.finora.banking.domain.exception.TransactionAlreadyRecordedException;
import com.finora.banking.domain.exception.EmailAlreadyExistsException;
import com.finora.banking.domain.model.Account;
import com.finora.banking.domain.model.BankTransaction;
import com.finora.banking.domain.model.EmailAddress;
import com.finora.banking.domain.model.Money;
import com.finora.banking.domain.model.Notification;
import com.finora.banking.domain.model.TransactionType;
import com.finora.banking.domain.model.User;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest
@Testcontainers
class PersistenceIT {

    private static final Instant CREATED_AT = Instant.parse("2026-11-27T12:00:00Z");

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17.11-alpine");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired private UserRepository users;
    @Autowired private AccountRepository accounts;
    @Autowired private TransactionRepository transactions;
    @Autowired private NotificationRepository notifications;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PlatformTransactionManager transactionManager;

    @BeforeEach
    void clearOnlyTheDisposableTestDatabase() {
        jdbc.execute("TRUNCATE banking.notifications, banking.transactions, banking.accounts, banking.users RESTART IDENTITY CASCADE");
    }

    @Test
    void persistsAndLoadsAllUserFieldsWithoutChangingTheEncodedPassword() {
        User user = createUser();
        assertThat(user.id()).isPositive();
        assertThat(users.findById(user.id())).contains(user);
        assertThat(users.findByEmail(new EmailAddress(" ANA@EXAMPLE.COM "))).contains(user);
        assertThat(user.passwordHash()).isEqualTo("encoded-password-for-test");
    }

    @Test
    void enforcesUniqueNormalizedEmails() {
        createUser();
        assertThatThrownBy(() -> users.save(User.register("Other", new EmailAddress("ANA@EXAMPLE.COM"),
                "another-encoded-password", CREATED_AT)))
                .isInstanceOf(EmailAlreadyExistsException.class);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO banking.users(name, email, password_hash, role, created_at)
                SELECT name, email, password_hash, role, created_at FROM banking.users LIMIT 1
                """))
                .isInstanceOf(DataIntegrityViolationException.class)
                .rootCause().hasMessageNotContaining("ana@example.com")
                .hasMessageNotContaining("another-encoded-password");
    }

    @Test
    void persistsAccountOwnershipBalanceStatusAndVersion() {
        Account account = createAccount(createUser().id(), "000001", "100.00");
        assertThat(account.id()).isPositive();
        assertThat(account.version()).isZero();
        assertThat(accounts.findById(account.id())).contains(account);
        Account updated = accounts.save(account.withdraw(money("30.00")));
        assertThat(updated.balance()).isEqualTo(money("70.00"));
        assertThat(updated.version()).isEqualTo(1L);
        Account inactive = accounts.save(updated.deactivate());
        assertThat(accounts.findById(account.id())).contains(inactive);
    }

    @Test
    void enforcesUniqueAccountNumbersAndExistingOwners() {
        User owner = createUser();
        createAccount(owner.id(), "000001", "10.00");
        assertThatThrownBy(() -> accounts.save(Account.open(owner.id(), "000001", CREATED_AT)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> accounts.save(Account.open(999L, "000002", CREATED_AT)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rejectsStaleUpdatesInsteadOfLosingMoney() {
        Account original = createAccount(createUser().id(), "000001", "100.00");
        accounts.save(original.withdraw(money("30.00")));
        assertThatThrownBy(() -> accounts.save(original.withdraw(money("50.00"))))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(accounts.findById(original.id()).orElseThrow().balance()).isEqualTo(money("70.00"));
    }

    @Test
    void refusesALockWithoutAnEnclosingTransaction() {
        assertThatThrownBy(() -> accounts.findByIdForUpdate(1L)).isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void persistsAllTransactionTypesAndKeepsTheJournalAppendOnly() {
        User user = createUser();
        Account source = createAccount(user.id(), "000001", "100.00");
        Account destination = createAccount(user.id(), "000002", "0.00");
        List<BankTransaction> operations = List.of(
                BankTransaction.completed(TransactionType.DEPOSIT, null, destination.id(), money("10.00"), CREATED_AT),
                BankTransaction.completed(TransactionType.WITHDRAWAL, source.id(), null, money("10.00"), CREATED_AT),
                BankTransaction.completed(TransactionType.TRANSFER, source.id(), destination.id(), money("10.00"), CREATED_AT));
        for (BankTransaction operation : operations) {
            BankTransaction saved = transactions.append(operation);
            assertThat(transactions.findById(saved.id())).contains(saved);
            assertThatThrownBy(() -> transactions.append(saved)).isInstanceOf(TransactionAlreadyRecordedException.class);
        }
        assertThat(countTransactions()).isEqualTo(3);
    }

    @Test
    void persistsNotificationAndItsFirstReadTime() {
        User user = createUser();
        Account account = createAccount(user.id(), "000001", "0.00");
        BankTransaction operation = transactions.append(BankTransaction.completed(
                TransactionType.DEPOSIT, null, account.id(), money("10.00"), CREATED_AT));
        Notification unread = notifications.save(Notification.unread(user.id(), operation.id(), "Operation completed", CREATED_AT));
        assertThat(notifications.findById(unread.id())).contains(unread);
        Notification read = notifications.save(unread.markRead(CREATED_AT.plusSeconds(1)));
        assertThat(notifications.findById(read.id())).contains(read);
        assertThatThrownBy(() -> notifications.save(Notification.unread(user.id(), operation.id(), "Duplicate", CREATED_AT)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"-0.01", "1.001", "1.000", "100000000000000000.00", "NaN", "Infinity"})
    void rejectsInvalidBalancesInTheDatabaseWithoutRounding(String invalidBalance) {
        Account account = createAccount(createUser().id(), "000001", "100.00");
        assertThatThrownBy(() -> jdbc.update("UPDATE banking.accounts SET balance = ?::numeric WHERE id = ?",
                invalidBalance, account.id())).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(accounts.findById(account.id()).orElseThrow().balance()).isEqualTo(money("100.00"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1.00", "1.001", "100000000000000000.00"})
    void rejectsInvalidJournalAmountsInTheDatabase(String amount) {
        Account account = createAccount(createUser().id(), "000001", "100.00");
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO banking.transactions(type, destination_account_id, amount, occurred_at, status)
                VALUES ('DEPOSIT', ?, ?::numeric, now(), 'COMPLETED')
                """, account.id(), amount)).isInstanceOf(DataIntegrityViolationException.class);
        assertThat(countTransactions()).isZero();
    }

    @Test
    void rejectsSameAccountTransfersAndInvalidAccountCombinationsInTheDatabase() {
        Account account = createAccount(createUser().id(), "000001", "100.00");
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO banking.transactions(type, source_account_id, destination_account_id, amount, occurred_at, status)
                VALUES ('TRANSFER', ?, ?, 1.00, now(), 'COMPLETED')
                """, account.id(), account.id())).isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.update("""
                INSERT INTO banking.transactions(type, source_account_id, amount, occurred_at, status)
                VALUES ('DEPOSIT', ?, 1.00, now(), 'COMPLETED')
                """, account.id())).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void rollsBackBothBalancesAndTheJournalWhenTheEnclosingTransactionFails() {
        User user = createUser();
        Account source = createAccount(user.id(), "000001", "100.00");
        Account destination = createAccount(user.id(), "000002", "20.00");
        TransactionTemplate unitOfWork = new TransactionTemplate(transactionManager);

        assertThatThrownBy(() -> unitOfWork.executeWithoutResult(status -> {
            accounts.save(accounts.findByIdForUpdate(source.id()).orElseThrow().withdraw(money("50.00")));
            accounts.save(accounts.findByIdForUpdate(destination.id()).orElseThrow().deposit(money("50.00")));
            transactions.append(BankTransaction.completed(TransactionType.TRANSFER, source.id(), destination.id(),
                    money("50.00"), CREATED_AT));
            throw new IllegalStateException("Simulated failure after all writes");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(accounts.findById(source.id()).orElseThrow()).isEqualTo(source);
        assertThat(accounts.findById(destination.id()).orElseThrow()).isEqualTo(destination);
        assertThat(countTransactions()).isZero();
    }

    @Test
    void serializesConcurrentWithdrawalsWithThePessimisticLock() throws Exception {
        Account account = createAccount(createUser().id(), "000001", "100.00");
        CountDownLatch start = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<Boolean> first = executor.submit(() -> withdrawAfterSignal(account.id(), start));
            Future<Boolean> second = executor.submit(() -> withdrawAfterSignal(account.id(), start));
            start.countDown();
            assertThat(List.of(first.get(10, TimeUnit.SECONDS), second.get(10, TimeUnit.SECONDS)))
                    .containsExactlyInAnyOrder(true, false);
        }
        assertThat(accounts.findById(account.id()).orElseThrow().balance()).isEqualTo(money("20.00"));
    }

    private boolean withdrawAfterSignal(long accountId, CountDownLatch start) throws InterruptedException {
        if (!start.await(5, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Timed out waiting for concurrent execution");
        }
        try {
            new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                jdbc.execute("SET LOCAL lock_timeout = '5s'");
                Account account = accounts.findByIdForUpdate(accountId).orElseThrow();
                accounts.save(account.withdraw(money("80.00")));
            });
            return true;
        } catch (InsufficientFundsException exception) {
            return false;
        }
    }

    private User createUser() {
        return users.save(User.register("Ana", new EmailAddress("ana@example.com"), "encoded-password-for-test", CREATED_AT));
    }

    private Account createAccount(long ownerId, String number, String balance) {
        Account account = Account.open(ownerId, number, CREATED_AT);
        if (new BigDecimal(balance).signum() > 0) {
            account = account.deposit(money(balance));
        }
        return accounts.save(account);
    }

    private int countTransactions() {
        return jdbc.queryForObject("SELECT count(*) FROM banking.transactions", Integer.class);
    }

    private static Money money(String amount) {
        return new Money(new BigDecimal(amount));
    }
}
