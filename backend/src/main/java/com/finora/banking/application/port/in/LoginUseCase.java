package com.finora.banking.application.port.in;

import com.finora.banking.application.model.AccessToken;
import com.finora.banking.application.model.LoginCommand;

public interface LoginUseCase {
    AccessToken login(LoginCommand command);
}
