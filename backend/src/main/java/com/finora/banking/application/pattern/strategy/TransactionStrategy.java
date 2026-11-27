package com.finora.banking.application.pattern.strategy;

import com.finora.banking.application.model.TransactionContext;
import com.finora.banking.application.model.TransactionPlan;
import com.finora.banking.domain.model.TransactionType;

public interface TransactionStrategy {
    TransactionType type();
    TransactionPlan execute(TransactionContext context);
}
