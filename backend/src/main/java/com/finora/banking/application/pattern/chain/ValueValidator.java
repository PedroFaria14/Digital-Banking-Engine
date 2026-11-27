package com.finora.banking.application.pattern.chain;

import com.finora.banking.application.exception.InvalidInputException;
import com.finora.banking.application.model.TransactionContext;

public final class ValueValidator extends TransactionValidator {
    public ValueValidator(TransactionValidator next) { super(next); }

    @Override
    protected void check(TransactionContext context) {
        try {
            context.command().amount().requirePositive();
        } catch (IllegalArgumentException exception) {
            throw new InvalidInputException("amount");
        }
    }
}
