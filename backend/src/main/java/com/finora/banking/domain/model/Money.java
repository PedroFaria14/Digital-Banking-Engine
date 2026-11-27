package com.finora.banking.domain.model;

import com.finora.banking.domain.exception.InsufficientFundsException;
import com.finora.banking.domain.exception.BalanceLimitExceededException;
import java.math.BigDecimal;
import java.util.Objects;

/** Money is an immutable, non-negative amount with two decimal places and no implicit rounding. */
public record Money(BigDecimal amount) {

    public static final BigDecimal MAXIMUM = new BigDecimal("99999999999999999.99");

    public Money {
        Objects.requireNonNull(amount, "Amount is required");
        if (amount.scale() > 2 || amount.signum() < 0 || amount.compareTo(MAXIMUM) > 0) {
            throw new IllegalArgumentException("Amount must be non-negative, within range and have at most two decimals");
        }
        amount = amount.setScale(2);
    }

    public static Money zero() {
        return new Money(BigDecimal.ZERO);
    }

    public Money add(Money other) {
        Objects.requireNonNull(other, "Amount is required");
        BigDecimal result = amount.add(other.amount);
        if (result.compareTo(MAXIMUM) > 0) {
            throw new BalanceLimitExceededException();
        }
        return new Money(result);
    }

    public Money subtract(Money other) {
        Objects.requireNonNull(other, "Amount is required");
        if (amount.compareTo(other.amount) < 0) {
            throw new InsufficientFundsException();
        }
        return new Money(amount.subtract(other.amount));
    }

    public void requirePositive() {
        if (amount.signum() == 0) {
            throw new IllegalArgumentException("Operation amount must be positive");
        }
    }
}
