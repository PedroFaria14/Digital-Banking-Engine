package com.finora.banking.application.model;

import com.finora.banking.domain.model.User;
import java.time.Instant;

/** UserProfile is an application result without credential material. */
public record UserProfile(long id, String name, String email, String role, Instant createdAt) {

    public static UserProfile from(User user) {
        return new UserProfile(user.id(), user.name(), user.email().value(), user.role().name(), user.createdAt());
    }

    @Override
    public String toString() {
        return "UserProfile[id=" + id + ", role=" + role + "]";
    }
}
