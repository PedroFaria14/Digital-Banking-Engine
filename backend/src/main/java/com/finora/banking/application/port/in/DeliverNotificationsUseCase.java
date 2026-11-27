package com.finora.banking.application.port.in;

import com.finora.banking.domain.event.TransactionCompleted;

public interface DeliverNotificationsUseCase {
    void deliver(TransactionCompleted event);
}
