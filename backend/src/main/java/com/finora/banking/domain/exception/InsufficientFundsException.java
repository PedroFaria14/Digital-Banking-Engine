package com.finora.banking.domain.exception;

public final class InsufficientFundsException extends RuntimeException {

    public InsufficientFundsException() {
        super("Account has insufficient funds");
    }
}
