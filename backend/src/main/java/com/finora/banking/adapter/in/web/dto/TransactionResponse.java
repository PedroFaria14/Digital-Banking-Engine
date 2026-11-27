package com.finora.banking.adapter.in.web.dto;

import com.finora.banking.domain.model.BankTransaction;
import java.math.BigDecimal;
import java.time.Instant;

public record TransactionResponse(long id, String type, Long sourceAccountId, Long destinationAccountId,
                                  BigDecimal amount, Instant occurredAt, String status) {
    public static TransactionResponse from(BankTransaction transaction) {
        return new TransactionResponse(transaction.id(), transaction.type().name(), transaction.sourceAccountId(),
                transaction.destinationAccountId(), transaction.amount().amount(), transaction.occurredAt(), transaction.status().name());
    }

    @Override public String toString() { return "TransactionResponse[id=" + id + ", type=" + type + "]"; }
}
