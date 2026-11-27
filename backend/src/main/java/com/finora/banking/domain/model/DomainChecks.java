package com.finora.banking.domain.model;

import java.util.Objects;

final class DomainChecks {

    private DomainChecks() {}

    static String text(String value, String field, int maximumLength) {
        Objects.requireNonNull(value, field + " is required");
        String normalized = value.strip();
        if (normalized.isEmpty() || normalized.length() > maximumLength
                || normalized.codePoints().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(field + " has an invalid length or contains control characters");
        }
        return normalized;
    }

    static long positiveId(Long value, String field) {
        if (value == null || value <= 0) {
            throw new IllegalArgumentException(field + " must be positive");
        }
        return value;
    }

    static void optionalId(Long value, String field) {
        if (value != null) {
            positiveId(value, field);
        }
    }
}
