package com.finora.banking.domain.exception;

public final class BalanceLimitExceededException extends RuntimeException {
    public BalanceLimitExceededException() {
        super("Account balance limit would be exceeded");
    }
}
