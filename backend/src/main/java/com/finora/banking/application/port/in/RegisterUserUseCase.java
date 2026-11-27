package com.finora.banking.application.port.in;

import com.finora.banking.application.model.RegisterUserCommand;
import com.finora.banking.application.model.UserProfile;

public interface RegisterUserUseCase {
    UserProfile register(RegisterUserCommand command);
}
