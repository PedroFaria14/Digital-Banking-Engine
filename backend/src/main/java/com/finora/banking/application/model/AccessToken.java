package com.finora.banking.application.model;

public record AccessToken(String value, long expiresIn) {

    @Override
    public String toString() {
        return "AccessToken[REDACTED]";
    }
}
