package com.finora.banking.application.usecase;

import com.finora.banking.application.exception.UserNotFoundException;
import com.finora.banking.application.model.PageQuery;
import com.finora.banking.application.model.PageResult;
import com.finora.banking.application.port.in.ListNotificationsUseCase;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import com.finora.banking.application.port.out.NotificationRepository;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.domain.model.Notification;

public final class ListNotificationsService implements ListNotificationsUseCase {
    private final NotificationRepository notifications;
    private final CurrentUserIdentity identity;
    private final UserRepository users;

    public ListNotificationsService(NotificationRepository notifications, CurrentUserIdentity identity, UserRepository users) {
        this.notifications = notifications;
        this.identity = identity;
        this.users = users;
    }

    @Override
    public PageResult<Notification> listOwnNotifications(PageQuery query) {
        long userId = identity.requireUserId();
        users.findById(userId).orElseThrow(UserNotFoundException::new);
        return notifications.findByUserId(userId, query);
    }
}
