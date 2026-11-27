package com.finora.banking.adapter.in.web.dto;

import com.finora.banking.adapter.in.web.validation.ValidStatementPeriod;
import com.finora.banking.domain.model.TransactionType;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;

@ValidStatementPeriod
public record StatementFiltersRequest(
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
        TransactionType type) {}
