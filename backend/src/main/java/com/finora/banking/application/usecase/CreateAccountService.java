package com.finora.banking.application.usecase;

import com.finora.banking.application.exception.UserNotFoundException;
import com.finora.banking.application.port.in.CreateAccountUseCase;
import com.finora.banking.application.port.out.AccountNumberGenerator;
import com.finora.banking.application.port.out.AccountRepository;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.domain.model.Account;
import java.time.Clock;
import java.time.temporal.ChronoUnit;

public final class CreateAccountService implements CreateAccountUseCase {
    private final AccountRepository accounts;
    private final CurrentUserIdentity identity;
    private final UserRepository users;
    private final AccountNumberGenerator numbers;
    private final Clock clock;

    public CreateAccountService(AccountRepository accounts, CurrentUserIdentity identity, UserRepository users,
                                AccountNumberGenerator numbers, Clock clock) {
        this.accounts = accounts;
        this.identity = identity;
        this.users = users;
        this.numbers = numbers;
        this.clock = clock;
    }

    @Override
    public Account createOwnAccount() {
        long userId = identity.requireUserId();
        users.findById(userId).orElseThrow(UserNotFoundException::new);
        return accounts.save(Account.open(userId, numbers.nextNumber(), clock.instant().truncatedTo(ChronoUnit.MICROS)));
    }
}
