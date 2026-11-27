package com.finora.banking.application.port.out;

public interface PasswordHasher {
    String hash(String password);
    boolean matches(String password, String encodedPassword);
}
