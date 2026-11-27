package com.finora.banking.adapter.out.event;

import com.finora.banking.application.port.out.TransactionEventPublisher;
import com.finora.banking.domain.event.TransactionCompleted;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SpringTransactionEventPublisher implements TransactionEventPublisher {
    private final ApplicationEventPublisher publisher;

    public SpringTransactionEventPublisher(ApplicationEventPublisher publisher) { this.publisher = publisher; }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void publish(TransactionCompleted event) {
        publisher.publishEvent(event);
    }
}
