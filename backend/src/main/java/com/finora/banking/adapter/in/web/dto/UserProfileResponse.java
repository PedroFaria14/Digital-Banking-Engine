package com.finora.banking.adapter.in.web.dto;

import com.finora.banking.application.model.UserProfile;
import java.time.Instant;

public record UserProfileResponse(long id, String name, String email, String role, Instant createdAt) {

    public static UserProfileResponse from(UserProfile profile) {
        return new UserProfileResponse(profile.id(), profile.name(), profile.email(), profile.role(), profile.createdAt());
    }

    @Override
    public String toString() {
        return "UserProfileResponse[id=" + id + "]";
    }
}
