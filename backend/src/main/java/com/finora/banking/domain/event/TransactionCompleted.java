package com.finora.banking.domain.event;

import com.finora.banking.domain.model.TransactionType;
import java.util.List;
import java.util.Objects;

/** Minimal in-process event. The journal ID identifies the completed operation. */
public record TransactionCompleted(long transactionId, TransactionType type, List<Long> recipientUserIds) {
    public TransactionCompleted {
        if (transactionId <= 0) throw new IllegalArgumentException("Transaction ID must be positive");
        Objects.requireNonNull(type, "Transaction type is required");
        Objects.requireNonNull(recipientUserIds, "Recipients are required");
        if (recipientUserIds.isEmpty() || recipientUserIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new IllegalArgumentException("Positive recipient IDs are required");
        }
        recipientUserIds = recipientUserIds.stream().distinct().sorted().toList();
    }

    @Override public String toString() { return "TransactionCompleted[type=" + type + "]"; }
}
