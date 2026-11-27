package com.finora.banking.adapter.in.web.dto;

import com.finora.banking.adapter.in.web.validation.ValidEmail;
import com.finora.banking.adapter.in.web.validation.ValidPassword;

public record LoginRequest(@ValidEmail String email, @ValidPassword String password) {

    public LoginRequest {
        email = email == null ? null : email.strip();
    }

    @Override
    public String toString() {
        return "LoginRequest[REDACTED]";
    }
}
