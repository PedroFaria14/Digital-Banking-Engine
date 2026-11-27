package com.finora.banking.domain.model;

import java.time.Instant;
import java.util.Objects;

public record Notification(Long id, Long userId, Long transactionId, String message, Instant readAt, Instant createdAt) {

    public Notification {
        DomainChecks.optionalId(id, "Notification ID");
        DomainChecks.positiveId(userId, "User ID");
        DomainChecks.positiveId(transactionId, "Transaction ID");
        message = DomainChecks.text(message, "Message", 500);
        Objects.requireNonNull(createdAt, "Creation time is required");
        if (readAt != null && readAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("Read time cannot precede creation time");
        }
    }

    public static Notification unread(long userId, long transactionId, String message, Instant createdAt) {
        return new Notification(null, userId, transactionId, message, null, createdAt);
    }

    public Notification markRead(Instant at) {
        Objects.requireNonNull(at, "Read time is required");
        if (readAt != null) {
            return this;
        }
        return new Notification(id, userId, transactionId, message, at, createdAt);
    }

    @Override
    public String toString() {
        return "Notification[id=" + id + ", read=" + (readAt != null) + "]";
    }
}
