package com.finora.banking.domain.exception;

public final class InactiveAccountException extends RuntimeException {

    public InactiveAccountException() {
        super("Account is not active");
    }
}
