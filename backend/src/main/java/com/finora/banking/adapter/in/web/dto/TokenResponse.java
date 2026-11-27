package com.finora.banking.adapter.in.web.dto;

import com.finora.banking.application.model.AccessToken;

public record TokenResponse(String accessToken, String tokenType, long expiresIn) {

    public static TokenResponse from(AccessToken token) {
        return new TokenResponse(token.value(), "Bearer", token.expiresIn());
    }

    @Override
    public String toString() {
        return "TokenResponse[REDACTED]";
    }
}
