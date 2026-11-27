package com.finora.banking.application.usecase;

import com.finora.banking.application.exception.InvalidInputException;
import com.finora.banking.application.exception.NotificationAccessDeniedException;
import com.finora.banking.application.exception.NotificationNotFoundException;
import com.finora.banking.application.port.in.MarkNotificationReadUseCase;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import com.finora.banking.application.port.out.NotificationRepository;
import com.finora.banking.domain.model.Notification;
import java.time.Clock;
import java.time.temporal.ChronoUnit;

public final class MarkNotificationReadService implements MarkNotificationReadUseCase {
    private final NotificationRepository notifications;
    private final CurrentUserIdentity identity;
    private final Clock clock;

    public MarkNotificationReadService(NotificationRepository notifications, CurrentUserIdentity identity, Clock clock) {
        this.notifications = notifications;
        this.identity = identity;
        this.clock = clock;
    }

    @Override
    public Notification markOwnNotificationRead(long id) {
        long userId = identity.requireUserId();
        if (id <= 0) throw new InvalidInputException("id");
        var notification = notifications.findById(id).orElseThrow(NotificationNotFoundException::new);
        if (notification.userId() != userId) throw new NotificationAccessDeniedException();
        if (notification.readAt() != null) return notification;
        var at = clock.instant().truncatedTo(ChronoUnit.MICROS);
        if (at.isBefore(notification.createdAt())) at = notification.createdAt();
        return notifications.markReadIfOwned(id, userId, at)
                .orElseThrow(NotificationNotFoundException::new);
    }
}
