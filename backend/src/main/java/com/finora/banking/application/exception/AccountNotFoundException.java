package com.finora.banking.application.exception;

public final class AccountNotFoundException extends RuntimeException {
    public AccountNotFoundException() {
        super("Account was not found");
    }
}
