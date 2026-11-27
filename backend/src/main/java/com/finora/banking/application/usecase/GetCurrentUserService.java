package com.finora.banking.application.usecase;

import com.finora.banking.application.exception.UserNotFoundException;
import com.finora.banking.application.model.UserProfile;
import com.finora.banking.application.port.in.GetCurrentUserUseCase;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import com.finora.banking.application.port.out.UserRepository;

public final class GetCurrentUserService implements GetCurrentUserUseCase {

    private final UserRepository users;
    private final CurrentUserIdentity identity;

    public GetCurrentUserService(UserRepository users, CurrentUserIdentity identity) {
        this.users = users;
        this.identity = identity;
    }

    @Override
    public UserProfile getCurrentUser() {
        return UserProfile.from(users.findById(identity.requireUserId()).orElseThrow(UserNotFoundException::new));
    }
}
