package com.finora.banking.application.port.out;

import com.finora.banking.domain.event.TransactionCompleted;

public interface TransactionEventPublisher {
    /** Registers delivery for the enclosing transaction; never publishes a replay as a new event. */
    void publish(TransactionCompleted event);
}
