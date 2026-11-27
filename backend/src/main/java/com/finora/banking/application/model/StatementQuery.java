package com.finora.banking.application.model;

import com.finora.banking.domain.model.TransactionType;
import java.time.Instant;
import java.util.Objects;

public record StatementQuery(PageQuery page, Instant from, Instant to, TransactionType type) {
    public StatementQuery {
        Objects.requireNonNull(page, "Pagination is required");
        StatementPeriodRules.validate(from, to);
    }
}
