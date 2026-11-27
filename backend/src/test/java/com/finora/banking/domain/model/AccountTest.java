package com.finora.banking.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.finora.banking.domain.exception.InactiveAccountException;
import com.finora.banking.domain.exception.InsufficientFundsException;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class AccountTest {

    private static final Instant CREATED_AT = Instant.parse("2026-11-27T12:00:00Z");

    @Test
    void opensAnActiveAccountWithZeroBalance() {
        Account account = Account.open(128L, "000001", CREATED_AT);
        assertThat(account.id()).isNull();
        assertThat(account.version()).isNull();
        assertThat(account.balance()).isEqualTo(Money.zero());
        assertThat(account.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(account.belongsTo(128L)).isTrue();
        assertThat(account.belongsTo(129L)).isFalse();
    }

    @Test
    void depositsFiftyIntoABalanceOfOneHundred() {
        Account original = Account.open(1L, "000001", CREATED_AT).deposit(money("100.00"));
        Account updated = original.deposit(money("50.00"));
        assertThat(updated.balance()).isEqualTo(money("150.00"));
        assertThat(original.balance()).isEqualTo(money("100.00"));
    }

    @Test
    void withdrawsThirtyFromABalanceOfEighty() {
        Account account = Account.open(1L, "000001", CREATED_AT).deposit(money("80.00"));
        assertThat(account.withdraw(money("30.00")).balance()).isEqualTo(money("50.00"));
    }

    @Test
    void allowsWithdrawingTheExactBalance() {
        Account account = Account.open(1L, "000001", CREATED_AT).deposit(money("80.00"));
        assertThat(account.withdraw(money("80.00")).balance()).isEqualTo(Money.zero());
    }

    @Test
    void rejectsInsufficientFundsWithoutChangingTheAccount() {
        Account account = Account.open(1L, "000001", CREATED_AT).deposit(money("80.00"));
        assertThatThrownBy(() -> account.withdraw(money("80.01"))).isInstanceOf(InsufficientFundsException.class);
        assertThat(account.balance()).isEqualTo(money("80.00"));
    }

    @Test
    void rejectsZeroForBothOperations() {
        Account account = Account.open(1L, "000001", CREATED_AT);
        assertThatThrownBy(() -> account.deposit(Money.zero())).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> account.withdraw(Money.zero())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsOperationsOnAnInactiveAccount() {
        Account inactive = Account.open(1L, "000001", CREATED_AT).deposit(money("100.00")).deactivate();
        assertThatThrownBy(() -> inactive.deposit(money("1.00"))).isInstanceOf(InactiveAccountException.class);
        assertThatThrownBy(() -> inactive.withdraw(money("1.00"))).isInstanceOf(InactiveAccountException.class);
        assertThat(inactive.balance()).isEqualTo(money("100.00"));
    }

    @Test
    void rejectsAnInvalidOwnerNumberOrPersistedVersion() {
        assertThatThrownBy(() -> Account.open(0L, "1", CREATED_AT)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Account.open(1L, "ABC", CREATED_AT)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Account(1L, 1L, "1", Money.zero(), AccountStatus.ACTIVE, null, CREATED_AT))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static Money money(String amount) {
        return new Money(new BigDecimal(amount));
    }
}
