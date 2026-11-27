package com.finora.banking.application.port.in;

import com.finora.banking.application.model.PageQuery;
import com.finora.banking.application.model.PageResult;
import com.finora.banking.domain.model.Notification;

public interface ListNotificationsUseCase {
    PageResult<Notification> listOwnNotifications(PageQuery query);
}
