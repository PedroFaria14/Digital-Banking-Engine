package com.finora.banking.application.pattern.chain;

import com.finora.banking.application.exception.AccountAccessDeniedException;
import com.finora.banking.application.model.TransactionContext;
import com.finora.banking.domain.model.Account;
import com.finora.banking.domain.model.TransactionType;

public final class OwnershipValidator extends TransactionValidator {
    public OwnershipValidator(TransactionValidator next) { super(next); }

    @Override
    protected void check(TransactionContext context) {
        Account controlled = context.command().type() == TransactionType.DEPOSIT ? context.destination() : context.source();
        if (!controlled.belongsTo(context.userId())) throw new AccountAccessDeniedException();
    }
}
