package com.finora.banking.infrastructure.config;

import com.finora.banking.application.port.in.DeliverNotificationsUseCase;
import com.finora.banking.application.port.in.GetAccountUseCase;
import com.finora.banking.application.port.in.GetStatementUseCase;
import com.finora.banking.application.port.in.ListNotificationsUseCase;
import com.finora.banking.application.port.in.MarkNotificationReadUseCase;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import com.finora.banking.application.port.out.NotificationRepository;
import com.finora.banking.application.port.out.TransactionRepository;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.application.usecase.CreateNotificationsService;
import com.finora.banking.application.usecase.GetStatementService;
import com.finora.banking.application.usecase.ListNotificationsService;
import com.finora.banking.application.usecase.MarkNotificationReadService;
import com.finora.banking.infrastructure.transaction.TransactionalNotificationDelivery;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class StatementNotificationConfiguration {
    @Bean
    GetStatementUseCase getStatementUseCase(GetAccountUseCase accounts, TransactionRepository transactions) {
        return new GetStatementService(accounts, transactions);
    }

    @Bean
    ListNotificationsUseCase listNotificationsUseCase(NotificationRepository notifications, CurrentUserIdentity identity,
                                                      UserRepository users) {
        return new ListNotificationsService(notifications, identity, users);
    }

    @Bean
    MarkNotificationReadUseCase markNotificationReadUseCase(NotificationRepository notifications,
                                                            CurrentUserIdentity identity, Clock clock) {
        return new MarkNotificationReadService(notifications, identity, clock);
    }

    @Bean
    DeliverNotificationsUseCase deliverNotificationsUseCase(NotificationRepository notifications, Clock clock) {
        return new TransactionalNotificationDelivery(new CreateNotificationsService(notifications, clock));
    }
}
