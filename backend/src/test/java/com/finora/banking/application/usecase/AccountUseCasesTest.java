package com.finora.banking.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.finora.banking.application.exception.AccountAccessDeniedException;
import com.finora.banking.application.exception.AccountNotFoundException;
import com.finora.banking.application.exception.InvalidInputException;
import com.finora.banking.application.model.PageQuery;
import com.finora.banking.application.model.PageResult;
import com.finora.banking.application.port.out.AccountNumberGenerator;
import com.finora.banking.application.port.out.AccountRepository;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.domain.model.Account;
import com.finora.banking.domain.model.AccountStatus;
import com.finora.banking.domain.model.EmailAddress;
import com.finora.banking.domain.model.Money;
import com.finora.banking.domain.model.User;
import com.finora.banking.domain.model.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class AccountUseCasesTest {
    @Mock private AccountRepository accounts;
    @Mock private CurrentUserIdentity identity;
    @Mock private UserRepository users;
    @Mock private AccountNumberGenerator numbers;

    @Test
    void createsAnActiveZeroBalanceAccountForTheAuthenticatedUserOnly() {
        when(identity.requireUserId()).thenReturn(128L);
        when(users.findById(128L)).thenReturn(Optional.of(user()));
        when(numbers.nextNumber()).thenReturn("100000000001");
        when(accounts.save(any())).thenAnswer(invocation -> {
            Account input = invocation.getArgument(0);
            return new Account(1L, input.userId(), input.number(), input.balance(), input.status(), 0L, input.createdAt());
        });
        var account = new CreateAccountService(accounts, identity, users, numbers, Clock.fixed(Instant.EPOCH, ZoneOffset.UTC))
                .createOwnAccount();
        assertThat(account.userId()).isEqualTo(128L);
        assertThat(account.balance()).isEqualTo(Money.zero());
        assertThat(account.status()).isEqualTo(AccountStatus.ACTIVE);
        assertThat(account.number()).isEqualTo("100000000001");
    }

    @Test
    void listsUsingTheAuthenticatedOwnerAndABoundedQuery() {
        when(identity.requireUserId()).thenReturn(128L);
        when(users.findById(128L)).thenReturn(Optional.of(user()));
        var query = new PageQuery(0, 20);
        when(accounts.findByUserId(128L, query)).thenReturn(new PageResult<>(List.of(), 0, 20, 0));
        assertThat(new ListAccountsService(accounts, identity, users).listOwnAccounts(query).items()).isEmpty();
        verify(accounts).findByUserId(128L, query);
    }

    @Test
    void distinguishesInvalidMissingAndForbiddenAccountsWithoutReturningTheirData() {
        when(identity.requireUserId()).thenReturn(128L);
        var service = new GetAccountService(accounts, identity);
        assertThatThrownBy(() -> service.getOwnAccount(0)).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> service.getOwnAccount(1)).isInstanceOf(AccountNotFoundException.class);
        when(accounts.findById(2L)).thenReturn(Optional.of(new Account(2L, 129L, "2", Money.zero(), AccountStatus.ACTIVE, 0L, Instant.EPOCH)));
        assertThatThrownBy(() -> service.getOwnAccount(2)).isInstanceOf(AccountAccessDeniedException.class);
    }

    @Test
    void boundsPaginationAndKeepsTheResultCollectionImmutable() {
        assertThatThrownBy(() -> new PageQuery(-1, 20)).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new PageQuery(10001, 20)).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new PageQuery(0, 0)).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new PageQuery(0, 101)).isInstanceOf(InvalidInputException.class);
        var values = new ArrayList<>(List.of("item"));
        var page = new PageResult<>(values, 0, 100, 101);
        values.clear();
        assertThat(page.items()).containsExactly("item");
        assertThat(page.totalPages()).isEqualTo(2L);
    }

    private User user() {
        return new User(128L, "Ana", new EmailAddress("ana@example.com"), "encoded-test-password", UserRole.CUSTOMER, Instant.EPOCH);
    }
}
