package com.finora.banking.application.pattern.chain;

import com.finora.banking.application.model.TransactionContext;
import com.finora.banking.domain.exception.InactiveAccountException;
import com.finora.banking.domain.model.AccountStatus;

public final class ActiveAccountValidator extends TransactionValidator {
    public ActiveAccountValidator(TransactionValidator next) { super(next); }

    @Override
    protected void check(TransactionContext context) {
        if (context.accounts().values().stream().anyMatch(account -> account.status() != AccountStatus.ACTIVE)) {
            throw new InactiveAccountException();
        }
    }
}
