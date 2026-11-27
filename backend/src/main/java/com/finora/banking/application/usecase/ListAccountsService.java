package com.finora.banking.application.usecase;

import com.finora.banking.application.exception.UserNotFoundException;
import com.finora.banking.application.model.PageQuery;
import com.finora.banking.application.model.PageResult;
import com.finora.banking.application.port.in.ListAccountsUseCase;
import com.finora.banking.application.port.out.AccountRepository;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.domain.model.Account;

public final class ListAccountsService implements ListAccountsUseCase {
    private final AccountRepository accounts;
    private final CurrentUserIdentity identity;
    private final UserRepository users;

    public ListAccountsService(AccountRepository accounts, CurrentUserIdentity identity, UserRepository users) {
        this.accounts = accounts;
        this.identity = identity;
        this.users = users;
    }

    @Override
    public PageResult<Account> listOwnAccounts(PageQuery query) {
        long userId = identity.requireUserId();
        users.findById(userId).orElseThrow(UserNotFoundException::new);
        return accounts.findByUserId(userId, query);
    }
}
