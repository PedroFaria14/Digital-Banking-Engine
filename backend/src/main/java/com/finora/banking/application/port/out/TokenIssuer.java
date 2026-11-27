package com.finora.banking.application.port.out;

import com.finora.banking.application.model.AccessToken;

public interface TokenIssuer {
    AccessToken issue(long userId);
}
