package com.finora.banking.application.pattern.chain;

import com.finora.banking.application.model.TransactionContext;
import com.finora.banking.domain.model.TransactionType;

public final class BalanceValidator extends TransactionValidator {
    public BalanceValidator(TransactionValidator next) { super(next); }

    @Override
    protected void check(TransactionContext context) {
        if (context.command().type() != TransactionType.DEPOSIT) {
            context.source().balance().subtract(context.command().amount());
        }
        if (context.command().type() != TransactionType.WITHDRAWAL) {
            context.destination().balance().add(context.command().amount());
        }
    }
}
