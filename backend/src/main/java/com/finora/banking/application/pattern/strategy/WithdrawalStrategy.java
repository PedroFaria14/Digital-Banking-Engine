package com.finora.banking.application.pattern.strategy;

import com.finora.banking.application.model.TransactionContext;
import com.finora.banking.application.model.TransactionPlan;
import com.finora.banking.domain.model.BankTransaction;
import com.finora.banking.domain.model.TransactionType;
import java.util.List;

public final class WithdrawalStrategy implements TransactionStrategy {
    @Override public TransactionType type() { return TransactionType.WITHDRAWAL; }

    @Override
    public TransactionPlan execute(TransactionContext context) {
        var updated = context.source().withdraw(context.command().amount());
        var transaction = BankTransaction.completed(type(), updated.id(), null, context.command().amount(), context.occurredAt());
        return new TransactionPlan(List.of(updated), transaction);
    }
}
