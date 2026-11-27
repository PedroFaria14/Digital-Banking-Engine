package com.finora.banking.adapter.out.event.observer;

import com.finora.banking.application.port.in.DeliverNotificationsUseCase;
import com.finora.banking.domain.event.TransactionCompleted;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Observer runs only after successful commit; notification failure cannot undo committed money. */
@Component
public class TransactionNotificationObserver {
    private static final Logger LOGGER = LoggerFactory.getLogger(TransactionNotificationObserver.class);
    private final DeliverNotificationsUseCase delivery;

    public TransactionNotificationObserver(DeliverNotificationsUseCase delivery) { this.delivery = delivery; }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onTransactionCompleted(TransactionCompleted event) {
        try {
            delivery.deliver(event);
        } catch (RuntimeException exception) {
            // No payload, database details or personal data in logs; this simulation has no delivery guarantee.
            LOGGER.error("Transaction notification delivery failed: exceptionType={}", exception.getClass().getSimpleName());
        }
    }
}
