package com.finora.banking.application.port.in;

import com.finora.banking.domain.model.Notification;

public interface MarkNotificationReadUseCase {
    Notification markOwnNotificationRead(long id);
}
