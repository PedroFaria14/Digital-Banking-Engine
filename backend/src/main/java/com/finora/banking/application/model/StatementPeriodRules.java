package com.finora.banking.application.model;

import com.finora.banking.application.exception.InvalidInputException;
import java.time.Instant;

/** Avoids database timestamp rounding and accepts a well-defined RFC3339 UTC year range. */
public final class StatementPeriodRules {
    private static final Instant MINIMUM = Instant.parse("0001-01-01T00:00:00Z");
    private static final Instant MAXIMUM = Instant.parse("9999-12-31T23:59:59.999999Z");

    private StatementPeriodRules() {}

    public static void validate(Instant from, Instant to) {
        validateInstant(from, "from");
        validateInstant(to, "to");
        if (from != null && to != null && !from.isBefore(to)) throw new InvalidInputException("to");
    }

    private static void validateInstant(Instant value, String field) {
        if (value != null && (value.isBefore(MINIMUM) || value.isAfter(MAXIMUM) || value.getNano() % 1000 != 0)) {
            throw new InvalidInputException(field);
        }
    }
}
