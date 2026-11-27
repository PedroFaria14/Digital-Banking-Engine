package com.finora.banking.domain.model;

import java.time.Instant;
import java.util.Objects;

public record BankTransaction(Long id, TransactionType type, Long sourceAccountId, Long destinationAccountId,
                              Money amount, Instant occurredAt, TransactionStatus status) {

    public BankTransaction {
        DomainChecks.optionalId(id, "Transaction ID");
        Objects.requireNonNull(type, "Transaction type is required");
        Objects.requireNonNull(amount, "Amount is required").requirePositive();
        Objects.requireNonNull(occurredAt, "Transaction time is required");
        Objects.requireNonNull(status, "Transaction status is required");
        DomainChecks.optionalId(sourceAccountId, "Source account ID");
        DomainChecks.optionalId(destinationAccountId, "Destination account ID");
        boolean validAccounts = switch (type) {
            case DEPOSIT -> sourceAccountId == null && destinationAccountId != null;
            case WITHDRAWAL -> sourceAccountId != null && destinationAccountId == null;
            case TRANSFER -> sourceAccountId != null && destinationAccountId != null
                    && !sourceAccountId.equals(destinationAccountId);
        };
        if (!validAccounts) {
            throw new IllegalArgumentException("Accounts do not match the transaction type");
        }
    }

    public static BankTransaction completed(TransactionType type, Long sourceId, Long destinationId,
                                            Money amount, Instant occurredAt) {
        return new BankTransaction(null, type, sourceId, destinationId, amount, occurredAt, TransactionStatus.COMPLETED);
    }

    @Override
    public String toString() {
        return "BankTransaction[id=" + id + ", type=" + type + ", status=" + status + "]";
    }
}
