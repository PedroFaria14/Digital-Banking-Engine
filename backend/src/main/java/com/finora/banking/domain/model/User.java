package com.finora.banking.domain.model;

import java.time.Instant;
import java.util.Objects;

public record User(Long id, String name, EmailAddress email, String passwordHash, UserRole role, Instant createdAt) {

    public User {
        DomainChecks.optionalId(id, "User ID");
        name = DomainChecks.text(name, "Name", 120);
        Objects.requireNonNull(email, "Email is required");
        passwordHash = DomainChecks.text(passwordHash, "Password hash", 255);
        Objects.requireNonNull(role, "Role is required");
        Objects.requireNonNull(createdAt, "Creation time is required");
    }

    public static User register(String name, EmailAddress email, String passwordHash, Instant createdAt) {
        return new User(null, name, email, passwordHash, UserRole.CUSTOMER, createdAt);
    }

    @Override
    public String toString() {
        return "User[id=" + id + ", role=" + role + "]";
    }
}
