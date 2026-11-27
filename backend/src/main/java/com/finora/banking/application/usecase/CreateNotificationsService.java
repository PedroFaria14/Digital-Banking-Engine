package com.finora.banking.application.usecase;

import com.finora.banking.application.port.in.DeliverNotificationsUseCase;
import com.finora.banking.application.port.out.NotificationRepository;
import com.finora.banking.domain.event.TransactionCompleted;
import com.finora.banking.domain.model.Notification;
import java.time.Clock;
import java.time.temporal.ChronoUnit;

public final class CreateNotificationsService implements DeliverNotificationsUseCase {
    private final NotificationRepository notifications;
    private final Clock clock;

    public CreateNotificationsService(NotificationRepository notifications, Clock clock) {
        this.notifications = notifications;
        this.clock = clock;
    }

    @Override
    public void deliver(TransactionCompleted event) {
        String messageKey = switch (event.type()) {
            case DEPOSIT -> "notification.deposit.completed";
            case WITHDRAWAL -> "notification.withdrawal.completed";
            case TRANSFER -> "notification.transfer.completed";
        };
        var createdAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
        for (long userId : event.recipientUserIds()) {
            notifications.createIfAbsent(Notification.unread(userId, event.transactionId(), messageKey, createdAt));
        }
    }
}
