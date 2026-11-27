package com.finora.banking.application.port.in;

import com.finora.banking.application.model.UserProfile;

public interface GetCurrentUserUseCase {
    UserProfile getCurrentUser();
}
