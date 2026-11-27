package com.finora.banking.infrastructure.transaction;

import com.finora.banking.application.port.in.DeliverNotificationsUseCase;
import com.finora.banking.domain.event.TransactionCompleted;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

public class TransactionalNotificationDelivery implements DeliverNotificationsUseCase {
    private final DeliverNotificationsUseCase delegate;

    public TransactionalNotificationDelivery(DeliverNotificationsUseCase delegate) { this.delegate = delegate; }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW, timeout = 5)
    public void deliver(TransactionCompleted event) {
        delegate.deliver(event);
    }
}
