package com.finora.banking.application.model;

import com.finora.banking.domain.model.EmailAddress;
import java.util.Objects;

public record RegisterUserCommand(String name, EmailAddress email, String password) {

    public RegisterUserCommand {
        Objects.requireNonNull(name, "Name is required");
        Objects.requireNonNull(email, "Email is required");
        PasswordPolicy.requireValid(password);
    }

    @Override
    public String toString() {
        return "RegisterUserCommand[REDACTED]";
    }
}
