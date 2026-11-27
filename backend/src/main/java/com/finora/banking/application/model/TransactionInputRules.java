package com.finora.banking.application.model;

import com.finora.banking.application.exception.InvalidInputException;
import com.finora.banking.domain.model.TransactionType;

/** Shared request-shape rules for the application and its HTTP validation adapter. */
public final class TransactionInputRules {
    private TransactionInputRules() {}

    public static void validate(TransactionType type, Long source, Long destination) {
        if (type == null) {
            throw new InvalidInputException("type");
        }
        if (source != null && source <= 0) {
            throw new InvalidInputException("sourceAccountId");
        }
        if (destination != null && destination <= 0) {
            throw new InvalidInputException("destinationAccountId");
        }
        switch (type) {
            case DEPOSIT -> {
                if (source != null) throw new InvalidInputException("sourceAccountId");
                if (destination == null) throw new InvalidInputException("destinationAccountId");
            }
            case WITHDRAWAL -> {
                if (source == null) throw new InvalidInputException("sourceAccountId");
                if (destination != null) throw new InvalidInputException("destinationAccountId");
            }
            case TRANSFER -> {
                if (source == null) throw new InvalidInputException("sourceAccountId");
                if (destination == null || destination.equals(source)) {
                    throw new InvalidInputException("destinationAccountId");
                }
            }
        }
    }
}
