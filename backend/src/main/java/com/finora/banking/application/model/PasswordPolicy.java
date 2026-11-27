package com.finora.banking.application.model;

import java.nio.charset.StandardCharsets;

public final class PasswordPolicy {

    private PasswordPolicy() {}

    public static boolean accepts(String password) {
        return password != null && !password.isBlank()
                && password.codePointCount(0, password.length()) >= 12
                && password.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public static void requireValid(String password) {
        if (!accepts(password)) {
            throw new IllegalArgumentException("Password must have at least 12 characters and at most 72 UTF-8 bytes");
        }
    }
}
