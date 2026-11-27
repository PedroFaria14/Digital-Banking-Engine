package com.finora.banking.application.exception;

public final class AccountAccessDeniedException extends RuntimeException {
    public AccountAccessDeniedException() {
        super("Account does not belong to the authenticated user");
    }
}
