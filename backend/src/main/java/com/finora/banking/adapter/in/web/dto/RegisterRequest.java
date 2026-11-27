package com.finora.banking.adapter.in.web.dto;

import com.finora.banking.adapter.in.web.validation.ValidEmail;
import com.finora.banking.adapter.in.web.validation.ValidPassword;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "{validation.name}")
        @Size(max = 120, message = "{validation.name}")
        @Pattern(regexp = "[^\\p{Cntrl}]*", message = "{validation.name}") String name,
        @ValidEmail String email,
        @ValidPassword String password) {

    public RegisterRequest {
        name = name == null ? null : name.strip();
        email = email == null ? null : email.strip();
    }

    @Override
    public String toString() {
        return "RegisterRequest[REDACTED]";
    }
}
