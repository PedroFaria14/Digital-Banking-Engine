package com.finora.banking.domain.model;

import com.finora.banking.domain.exception.InactiveAccountException;
import java.time.Instant;
import java.util.Objects;

public record Account(Long id, Long userId, String number, Money balance,
                      AccountStatus status, Long version, Instant createdAt) {

    public Account {
        DomainChecks.optionalId(id, "Account ID");
        DomainChecks.positiveId(userId, "Owner ID");
        number = DomainChecks.text(number, "Account number", 20);
        if (!number.matches("[0-9]{1,20}")) {
            throw new IllegalArgumentException("Account number must contain only digits");
        }
        Objects.requireNonNull(balance, "Balance is required");
        Objects.requireNonNull(status, "Status is required");
        Objects.requireNonNull(createdAt, "Creation time is required");
        if ((id == null && version != null) || (id != null && (version == null || version < 0))) {
            throw new IllegalArgumentException("Account identity and version must be consistent");
        }
    }

    public static Account open(long userId, String number, Instant createdAt) {
        return new Account(null, userId, number, Money.zero(), AccountStatus.ACTIVE, null, createdAt);
    }

    public Account deposit(Money amount) {
        requireActive();
        Objects.requireNonNull(amount, "Amount is required").requirePositive();
        return withBalance(balance.add(amount));
    }

    public Account withdraw(Money amount) {
        requireActive();
        Objects.requireNonNull(amount, "Amount is required").requirePositive();
        return withBalance(balance.subtract(amount));
    }

    public Account deactivate() {
        return new Account(id, userId, number, balance, AccountStatus.INACTIVE, version, createdAt);
    }

    public boolean belongsTo(long ownerId) {
        return userId == ownerId;
    }

    private Account withBalance(Money updatedBalance) {
        return new Account(id, userId, number, updatedBalance, status, version, createdAt);
    }

    private void requireActive() {
        if (status != AccountStatus.ACTIVE) {
            throw new InactiveAccountException();
        }
    }

    @Override
    public String toString() {
        return "Account[id=" + id + ", status=" + status + ", version=" + version + "]";
    }
}
