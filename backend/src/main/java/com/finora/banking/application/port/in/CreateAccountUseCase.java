package com.finora.banking.application.port.in;

import com.finora.banking.domain.model.Account;

public interface CreateAccountUseCase {
    Account createOwnAccount();
}
