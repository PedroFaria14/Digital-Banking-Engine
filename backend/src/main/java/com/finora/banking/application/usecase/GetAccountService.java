package com.finora.banking.application.usecase;

import com.finora.banking.application.exception.AccountAccessDeniedException;
import com.finora.banking.application.exception.AccountNotFoundException;
import com.finora.banking.application.exception.InvalidInputException;
import com.finora.banking.application.port.in.GetAccountUseCase;
import com.finora.banking.application.port.out.AccountRepository;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import com.finora.banking.domain.model.Account;

public final class GetAccountService implements GetAccountUseCase {
    private final AccountRepository accounts;
    private final CurrentUserIdentity identity;

    public GetAccountService(AccountRepository accounts, CurrentUserIdentity identity) {
        this.accounts = accounts;
        this.identity = identity;
    }

    @Override
    public Account getOwnAccount(long id) {
        long userId = identity.requireUserId();
        if (id <= 0) throw new InvalidInputException("id");
        Account account = accounts.findById(id).orElseThrow(AccountNotFoundException::new);
        if (!account.belongsTo(userId)) throw new AccountAccessDeniedException();
        return account;
    }
}
