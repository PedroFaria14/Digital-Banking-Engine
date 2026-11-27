package com.finora.banking.application.pattern.chain;

import com.finora.banking.application.model.TransactionContext;

/** Immutable Chain of Responsibility; a rejection stops all subsequent checks. */
public abstract class TransactionValidator {
    private final TransactionValidator next;

    protected TransactionValidator(TransactionValidator next) {
        this.next = next;
    }

    public final void validate(TransactionContext context) {
        check(context);
        if (next != null) next.validate(context);
    }

    protected abstract void check(TransactionContext context);
}
