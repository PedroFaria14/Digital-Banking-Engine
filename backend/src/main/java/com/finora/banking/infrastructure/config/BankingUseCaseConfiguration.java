package com.finora.banking.infrastructure.config;

import com.finora.banking.application.pattern.chain.AccountExistenceValidator;
import com.finora.banking.application.pattern.chain.ActiveAccountValidator;
import com.finora.banking.application.pattern.chain.BalanceValidator;
import com.finora.banking.application.pattern.chain.OwnershipValidator;
import com.finora.banking.application.pattern.chain.ValueValidator;
import com.finora.banking.application.pattern.facade.TransactionFacade;
import com.finora.banking.application.pattern.factory.TransactionStrategyFactory;
import com.finora.banking.application.pattern.strategy.DepositStrategy;
import com.finora.banking.application.pattern.strategy.TransferStrategy;
import com.finora.banking.application.pattern.strategy.WithdrawalStrategy;
import com.finora.banking.application.port.in.CreateAccountUseCase;
import com.finora.banking.application.port.in.GetAccountUseCase;
import com.finora.banking.application.port.in.ListAccountsUseCase;
import com.finora.banking.application.port.in.ProcessTransactionUseCase;
import com.finora.banking.application.port.out.AccountNumberGenerator;
import com.finora.banking.application.port.out.AccountRepository;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import com.finora.banking.application.port.out.TransactionIdempotencyRepository;
import com.finora.banking.application.port.out.TransactionRepository;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.application.port.out.TransactionEventPublisher;
import com.finora.banking.application.usecase.CreateAccountService;
import com.finora.banking.application.usecase.GetAccountService;
import com.finora.banking.application.usecase.ListAccountsService;
import com.finora.banking.infrastructure.transaction.TransactionalTransactionFacade;
import java.time.Clock;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class BankingUseCaseConfiguration {
    @Bean
    CreateAccountUseCase createAccountUseCase(AccountRepository accounts, CurrentUserIdentity identity,
                                             UserRepository users, AccountNumberGenerator numbers, Clock clock) {
        return new CreateAccountService(accounts, identity, users, numbers, clock);
    }

    @Bean
    GetAccountUseCase getAccountUseCase(AccountRepository accounts, CurrentUserIdentity identity) {
        return new GetAccountService(accounts, identity);
    }

    @Bean
    ListAccountsUseCase listAccountsUseCase(AccountRepository accounts, CurrentUserIdentity identity, UserRepository users) {
        return new ListAccountsService(accounts, identity, users);
    }

    @Bean
    ProcessTransactionUseCase processTransactionUseCase(AccountRepository accounts, TransactionRepository transactions,
                                                       TransactionIdempotencyRepository idempotency,
                                                       CurrentUserIdentity identity, UserRepository users, Clock clock,
                                                       TransactionEventPublisher events) {
        var chain = new ValueValidator(new AccountExistenceValidator(new OwnershipValidator(
                new ActiveAccountValidator(new BalanceValidator(null)))));
        var factory = new TransactionStrategyFactory(List.of(new DepositStrategy(), new WithdrawalStrategy(), new TransferStrategy()));
        var facade = new TransactionFacade(accounts, transactions, idempotency, identity, users, chain, factory, clock, events);
        return new TransactionalTransactionFacade(facade);
    }
}
