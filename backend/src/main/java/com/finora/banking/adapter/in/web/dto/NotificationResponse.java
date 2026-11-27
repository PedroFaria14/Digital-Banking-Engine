package com.finora.banking.adapter.in.web.dto;

import com.finora.banking.domain.model.Notification;
import java.time.Instant;

public record NotificationResponse(long id, long transactionId, String message, Instant readAt, Instant createdAt) {
    public static NotificationResponse from(Notification notification, String localizedMessage) {
        return new NotificationResponse(notification.id(), notification.transactionId(), localizedMessage,
                notification.readAt(), notification.createdAt());
    }

    @Override public String toString() { return "NotificationResponse[id=" + id + ", read=" + (readAt != null) + "]"; }
}
