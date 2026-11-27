package com.finora.banking.application.pattern.strategy;

import com.finora.banking.application.model.TransactionContext;
import com.finora.banking.application.model.TransactionPlan;
import com.finora.banking.domain.model.BankTransaction;
import com.finora.banking.domain.model.TransactionType;
import java.util.List;

public final class TransferStrategy implements TransactionStrategy {
    @Override public TransactionType type() { return TransactionType.TRANSFER; }

    @Override
    public TransactionPlan execute(TransactionContext context) {
        var source = context.source().withdraw(context.command().amount());
        var destination = context.destination().deposit(context.command().amount());
        var transaction = BankTransaction.completed(type(), source.id(), destination.id(),
                context.command().amount(), context.occurredAt());
        return new TransactionPlan(List.of(source, destination), transaction);
    }
}
