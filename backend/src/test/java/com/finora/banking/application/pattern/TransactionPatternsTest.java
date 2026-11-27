package com.finora.banking.application.pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finora.banking.application.exception.AccountAccessDeniedException;
import com.finora.banking.application.exception.AccountNotFoundException;
import com.finora.banking.application.exception.InvalidInputException;
import com.finora.banking.application.model.ProcessTransactionCommand;
import com.finora.banking.application.model.TransactionContext;
import com.finora.banking.application.pattern.chain.AccountExistenceValidator;
import com.finora.banking.application.pattern.chain.ActiveAccountValidator;
import com.finora.banking.application.pattern.chain.BalanceValidator;
import com.finora.banking.application.pattern.chain.OwnershipValidator;
import com.finora.banking.application.pattern.chain.TransactionValidator;
import com.finora.banking.application.pattern.chain.ValueValidator;
import com.finora.banking.application.pattern.factory.TransactionStrategyFactory;
import com.finora.banking.application.pattern.strategy.DepositStrategy;
import com.finora.banking.application.pattern.strategy.TransferStrategy;
import com.finora.banking.application.pattern.strategy.WithdrawalStrategy;
import com.finora.banking.domain.exception.BalanceLimitExceededException;
import com.finora.banking.domain.exception.InactiveAccountException;
import com.finora.banking.domain.exception.InsufficientFundsException;
import com.finora.banking.domain.model.Account;
import com.finora.banking.domain.model.AccountStatus;
import com.finora.banking.domain.model.Money;
import com.finora.banking.domain.model.TransactionType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransactionPatternsTest {
    private final TransactionStrategyFactory factory = new TransactionStrategyFactory(
            List.of(new DepositStrategy(), new WithdrawalStrategy(), new TransferStrategy()));

    @Test
    void factorySelectsEachSupportedStrategyAndRejectsBrokenConfigurations() {
        assertThat(factory.forType(TransactionType.DEPOSIT)).isInstanceOf(DepositStrategy.class);
        assertThat(factory.forType(TransactionType.WITHDRAWAL)).isInstanceOf(WithdrawalStrategy.class);
        assertThat(factory.forType(TransactionType.TRANSFER)).isInstanceOf(TransferStrategy.class);
        assertThatThrownBy(() -> new TransactionStrategyFactory(List.of(new DepositStrategy())))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TransactionStrategyFactory(List.of(new DepositStrategy(), new DepositStrategy(),
                new WithdrawalStrategy(), new TransferStrategy()))).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void depositAndWithdrawalStrategiesImplementTheDocumentedExamples() {
        Account source = account(1, 1, "80.00");
        var withdrawal = context(TransactionType.WITHDRAWAL, 1L, null, "30.00", Map.of(1L, source));
        chain().validate(withdrawal);
        assertThat(factory.forType(withdrawal.command().type()).execute(withdrawal).updatedAccounts().getFirst().balance())
                .isEqualTo(money("50.00"));
        var deposit = context(TransactionType.DEPOSIT, null, 2L, "50.00", Map.of(2L, account(2, 1, "100.00")));
        chain().validate(deposit);
        assertThat(factory.forType(deposit.command().type()).execute(deposit).updatedAccounts().getFirst().balance())
                .isEqualTo(money("150.00"));
        assertThat(source.balance()).isEqualTo(money("80.00"));
    }

    @Test
    void transferStrategyPlansBothChangesWithoutMutatingTheOriginalAccounts() {
        Account source = account(2, 1, "100.00");
        Account destination = account(1, 2, "20.00");
        var context = context(TransactionType.TRANSFER, 2L, 1L, "50.00", Map.of(2L, source, 1L, destination));
        chain().validate(context);
        var plan = factory.forType(TransactionType.TRANSFER).execute(context);
        assertThat(plan.updatedAccounts()).extracting(Account::balance).containsExactly(money("50.00"), money("70.00"));
        assertThat(plan.transaction().sourceAccountId()).isEqualTo(2L);
        assertThat(plan.transaction().destinationAccountId()).isEqualTo(1L);
        assertThat(source.balance()).isEqualTo(money("100.00"));
        assertThat(destination.balance()).isEqualTo(money("20.00"));
        assertThat(context.command().orderedAccountIds()).containsExactly(1L, 2L);
    }

    @Test
    void chainStopsOnValueBeforeLookingForMissingAccounts() {
        var context = context(TransactionType.DEPOSIT, null, 1L, "0.00", Map.of());
        assertThatThrownBy(() -> chain().validate(context)).isInstanceOf(InvalidInputException.class);
    }

    @Test
    void chainRejectsMissingAccounts() {
        var context = context(TransactionType.DEPOSIT, null, 1L, "10.00", Map.of());
        assertThatThrownBy(() -> chain().validate(context)).isInstanceOf(AccountNotFoundException.class);
    }

    @Test
    void chainChecksOwnershipBeforeDisclosingAccountStateOrBalance() {
        Account other = account(1, 2, "0.00").deactivate();
        var context = context(TransactionType.WITHDRAWAL, 1L, null, "10.00", Map.of(1L, other));
        assertThatThrownBy(() -> chain().validate(context)).isInstanceOf(AccountAccessDeniedException.class);
    }

    @Test
    void chainRequiresActiveAccountsAndSufficientFundsOnlyForDebits() {
        var inactive = context(TransactionType.DEPOSIT, null, 1L, "10.00", Map.of(1L, account(1, 1, "0.00").deactivate()));
        assertThatThrownBy(() -> chain().validate(inactive)).isInstanceOf(InactiveAccountException.class);
        var withdrawal = context(TransactionType.WITHDRAWAL, 1L, null, "10.00", Map.of(1L, account(1, 1, "0.00")));
        assertThatThrownBy(() -> chain().validate(withdrawal)).isInstanceOf(InsufficientFundsException.class);
        chain().validate(context(TransactionType.DEPOSIT, null, 1L, "10.00", Map.of(1L, account(1, 1, "0.00"))));
    }

    @Test
    void chainRejectsBalanceOverflowBeforeProducingAnyPlan() {
        var context = context(TransactionType.DEPOSIT, null, 1L, "0.01", Map.of(1L,
                new Account(1L, 1L, "1", new Money(Money.MAXIMUM), AccountStatus.ACTIVE, 0L, Instant.EPOCH)));
        assertThatThrownBy(() -> chain().validate(context)).isInstanceOf(BalanceLimitExceededException.class);
    }

    @Test
    void commandRejectsSameAccountTransferAndMismatchedAccountFields() {
        assertThatThrownBy(() -> command(TransactionType.TRANSFER, 1L, 1L, "10.00")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> command(TransactionType.DEPOSIT, 1L, 2L, "10.00")).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> command(TransactionType.WITHDRAWAL, 1L, 2L, "10.00")).isInstanceOf(InvalidInputException.class);
    }

    private TransactionValidator chain() {
        return new ValueValidator(new AccountExistenceValidator(new OwnershipValidator(new ActiveAccountValidator(new BalanceValidator(null)))));
    }

    private TransactionContext context(TransactionType type, Long source, Long destination, String amount, Map<Long, Account> accounts) {
        return new TransactionContext(1L, command(type, source, destination, amount), accounts, Instant.EPOCH);
    }

    private ProcessTransactionCommand command(TransactionType type, Long source, Long destination, String amount) {
        return new ProcessTransactionCommand(type, source, destination, money(amount), UUID.randomUUID());
    }

    private Account account(long id, long owner, String balance) {
        return new Account(id, owner, Long.toString(id), money(balance), AccountStatus.ACTIVE, 0L, Instant.EPOCH);
    }

    private Money money(String value) { return new Money(new BigDecimal(value)); }
}
