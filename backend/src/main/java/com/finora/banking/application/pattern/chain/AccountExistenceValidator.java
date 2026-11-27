package com.finora.banking.application.pattern.chain;

import com.finora.banking.application.exception.AccountNotFoundException;
import com.finora.banking.application.model.TransactionContext;

public final class AccountExistenceValidator extends TransactionValidator {
    public AccountExistenceValidator(TransactionValidator next) { super(next); }

    @Override
    protected void check(TransactionContext context) {
        if (!context.accounts().keySet().containsAll(context.command().orderedAccountIds())) {
            throw new AccountNotFoundException();
        }
    }
}
