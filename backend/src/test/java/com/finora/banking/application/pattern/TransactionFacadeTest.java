package com.finora.banking.application.pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.finora.banking.application.exception.AccountAccessDeniedException;
import com.finora.banking.application.exception.IdempotencyKeyReusedException;
import com.finora.banking.application.exception.UserNotFoundException;
import com.finora.banking.application.model.ProcessTransactionCommand;
import com.finora.banking.application.pattern.chain.AccountExistenceValidator;
import com.finora.banking.application.pattern.chain.ActiveAccountValidator;
import com.finora.banking.application.pattern.chain.BalanceValidator;
import com.finora.banking.application.pattern.chain.OwnershipValidator;
import com.finora.banking.application.pattern.chain.ValueValidator;
import com.finora.banking.application.pattern.facade.TransactionFacade;
import com.finora.banking.application.pattern.factory.TransactionStrategyFactory;
import com.finora.banking.application.pattern.strategy.DepositStrategy;
import com.finora.banking.application.pattern.strategy.TransferStrategy;
import com.finora.banking.application.pattern.strategy.WithdrawalStrategy;
import com.finora.banking.application.port.out.AccountRepository;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import com.finora.banking.application.port.out.TransactionIdempotencyRepository;
import com.finora.banking.application.port.out.TransactionRepository;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.application.port.out.TransactionEventPublisher;
import com.finora.banking.domain.model.Account;
import com.finora.banking.domain.model.AccountStatus;
import com.finora.banking.domain.model.BankTransaction;
import com.finora.banking.domain.model.EmailAddress;
import com.finora.banking.domain.model.Money;
import com.finora.banking.domain.model.TransactionStatus;
import com.finora.banking.domain.model.TransactionType;
import com.finora.banking.domain.model.User;
import com.finora.banking.domain.model.UserRole;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TransactionFacadeTest {
    @Mock private AccountRepository accounts;
    @Mock private TransactionRepository transactions;
    @Mock private TransactionIdempotencyRepository idempotency;
    @Mock private CurrentUserIdentity identity;
    @Mock private UserRepository users;
    @Mock private TransactionEventPublisher events;
    private TransactionFacade facade;
    private final UUID key = UUID.randomUUID();

    @BeforeEach
    void configure() {
        var chain = new ValueValidator(new AccountExistenceValidator(new OwnershipValidator(new ActiveAccountValidator(new BalanceValidator(null)))));
        var factory = new TransactionStrategyFactory(List.of(new DepositStrategy(), new WithdrawalStrategy(), new TransferStrategy()));
        facade = new TransactionFacade(accounts, transactions, idempotency, identity, users, chain, factory,
                Clock.fixed(Instant.EPOCH, ZoneOffset.UTC), events);
    }

    @Test
    void locksAndWritesAccountsInAscendingOrderThenRecordsTheJournalAndKey() {
        prepareUser();
        when(accounts.findByIdForUpdate(1L)).thenReturn(Optional.of(account(1, 2, "20.00")));
        when(accounts.findByIdForUpdate(2L)).thenReturn(Optional.of(account(2, 1, "100.00")));
        when(transactions.append(any())).thenAnswer(invocation -> saved(invocation.getArgument(0)));
        assertThat(facade.process(command("50.00")).id()).isEqualTo(42L);
        var order = inOrder(idempotency, accounts, transactions, events);
        order.verify(idempotency).findWithLock(1L, key);
        order.verify(accounts).findByIdForUpdate(1L);
        order.verify(accounts).findByIdForUpdate(2L);
        order.verify(accounts).save(argThat(account -> account.id() == 1L && account.balance().equals(money("70.00"))));
        order.verify(accounts).save(argThat(account -> account.id() == 2L && account.balance().equals(money("50.00"))));
        order.verify(transactions).append(any());
        order.verify(idempotency).record(1L, key, 42L);
        order.verify(events).publish(argThat(event -> event.transactionId() == 42L
                && event.recipientUserIds().equals(List.of(1L, 2L))));
    }

    @Test
    void replaysAnExistingResultWithoutTouchingAccountsOrAppendingAgain() {
        prepareUser();
        var previous = saved(BankTransaction.completed(TransactionType.TRANSFER, 2L, 1L, money("50.00"), Instant.EPOCH));
        when(idempotency.findWithLock(1L, key)).thenReturn(Optional.of(previous));
        assertThat(facade.process(command("50.0"))).isEqualTo(previous);
        verifyNoInteractions(accounts, transactions, events);
        verify(idempotency, never()).record(1L, key, 42L);
    }

    @Test
    void rejectsReusingAKeyForAnotherPayloadWithoutWriting() {
        prepareUser();
        when(idempotency.findWithLock(1L, key)).thenReturn(Optional.of(saved(
                BankTransaction.completed(TransactionType.TRANSFER, 2L, 1L, money("50.00"), Instant.EPOCH))));
        assertThatThrownBy(() -> facade.process(command("60.00"))).isInstanceOf(IdempotencyKeyReusedException.class);
        verifyNoInteractions(accounts, transactions, events);
    }

    @Test
    void stopsBeforeWritingWhenOwnershipFails() {
        prepareUser();
        when(accounts.findByIdForUpdate(1L)).thenReturn(Optional.of(account(1, 1, "20.00")));
        when(accounts.findByIdForUpdate(2L)).thenReturn(Optional.of(account(2, 2, "100.00")));
        assertThatThrownBy(() -> facade.process(command("50.00"))).isInstanceOf(AccountAccessDeniedException.class);
        verify(accounts, never()).save(any());
        verifyNoInteractions(transactions, events);
    }

    @Test
    void rejectsADeletedPrincipalBeforeAcquiringAnyOperationLocks() {
        when(identity.requireUserId()).thenReturn(1L);
        assertThatThrownBy(() -> facade.process(command("50.00"))).isInstanceOf(UserNotFoundException.class);
        verifyNoInteractions(idempotency, accounts, transactions, events);
    }

    private void prepareUser() {
        when(identity.requireUserId()).thenReturn(1L);
        when(users.findById(1L)).thenReturn(Optional.of(new User(1L, "Ana", new EmailAddress("ana@example.com"),
                "encoded-test-password", UserRole.CUSTOMER, Instant.EPOCH)));
    }

    private ProcessTransactionCommand command(String amount) {
        return new ProcessTransactionCommand(TransactionType.TRANSFER, 2L, 1L, money(amount), key);
    }

    private BankTransaction saved(BankTransaction transaction) {
        return new BankTransaction(42L, transaction.type(), transaction.sourceAccountId(), transaction.destinationAccountId(),
                transaction.amount(), transaction.occurredAt(), TransactionStatus.COMPLETED);
    }

    private Account account(long id, long owner, String balance) {
        return new Account(id, owner, Long.toString(id), money(balance), AccountStatus.ACTIVE, 0L, Instant.EPOCH);
    }

    private Money money(String amount) { return new Money(new BigDecimal(amount)); }
}
