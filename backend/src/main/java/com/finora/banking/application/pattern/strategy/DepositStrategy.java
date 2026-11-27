package com.finora.banking.application.pattern.strategy;

import com.finora.banking.application.model.TransactionContext;
import com.finora.banking.application.model.TransactionPlan;
import com.finora.banking.domain.model.BankTransaction;
import com.finora.banking.domain.model.TransactionType;
import java.util.List;

public final class DepositStrategy implements TransactionStrategy {
    @Override public TransactionType type() { return TransactionType.DEPOSIT; }

    @Override
    public TransactionPlan execute(TransactionContext context) {
        var updated = context.destination().deposit(context.command().amount());
        var transaction = BankTransaction.completed(type(), null, updated.id(), context.command().amount(), context.occurredAt());
        return new TransactionPlan(List.of(updated), transaction);
    }
}
