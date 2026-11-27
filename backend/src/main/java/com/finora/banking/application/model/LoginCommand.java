package com.finora.banking.application.model;

import com.finora.banking.domain.model.EmailAddress;
import java.util.Objects;

public record LoginCommand(EmailAddress email, String password) {

    public LoginCommand {
        Objects.requireNonNull(email, "Email is required");
        PasswordPolicy.requireValid(password);
    }

    @Override
    public String toString() {
        return "LoginCommand[REDACTED]";
    }
}
