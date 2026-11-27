package com.finora.banking.application.usecase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.finora.banking.application.exception.AccountAccessDeniedException;
import com.finora.banking.application.exception.InvalidInputException;
import com.finora.banking.application.exception.NotificationAccessDeniedException;
import com.finora.banking.application.exception.NotificationNotFoundException;
import com.finora.banking.application.model.PageQuery;
import com.finora.banking.application.model.PageResult;
import com.finora.banking.application.model.StatementQuery;
import com.finora.banking.application.port.in.GetAccountUseCase;
import com.finora.banking.application.port.out.CurrentUserIdentity;
import com.finora.banking.application.port.out.NotificationRepository;
import com.finora.banking.application.port.out.TransactionRepository;
import com.finora.banking.application.port.out.UserRepository;
import com.finora.banking.domain.event.TransactionCompleted;
import com.finora.banking.domain.model.Account;
import com.finora.banking.domain.model.EmailAddress;
import com.finora.banking.domain.model.Notification;
import com.finora.banking.domain.model.TransactionType;
import com.finora.banking.domain.model.User;
import com.finora.banking.domain.model.UserRole;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class StatementNotificationUseCasesTest {
    private static final Instant NOW = Instant.parse("2026-11-27T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    @Mock private GetAccountUseCase accounts;
    @Mock private TransactionRepository transactions;
    @Mock private NotificationRepository notifications;
    @Mock private CurrentUserIdentity identity;
    @Mock private UserRepository users;

    @Test
    void checksAccountOwnershipBeforeQueryingTheStatement() {
        var query = new StatementQuery(new PageQuery(0, 20), null, null, TransactionType.DEPOSIT);
        when(accounts.getOwnAccount(1L)).thenReturn(Account.open(1L, "1", NOW));
        when(transactions.findByAccountId(1L, query)).thenReturn(new PageResult<>(List.of(), 0, 20, 0));
        assertThat(new GetStatementService(accounts, transactions).getOwnAccountStatement(1L, query).items()).isEmpty();
        var order = inOrder(accounts, transactions);
        order.verify(accounts).getOwnAccount(1L);
        order.verify(transactions).findByAccountId(1L, query);
    }

    @Test
    void neverQueriesTransactionsWhenTheAccountIsForbidden() {
        when(accounts.getOwnAccount(2L)).thenThrow(new AccountAccessDeniedException());
        assertThatThrownBy(() -> new GetStatementService(accounts, transactions).getOwnAccountStatement(2L,
                new StatementQuery(new PageQuery(0, 20), null, null, null))).isInstanceOf(AccountAccessDeniedException.class);
        verifyNoInteractions(transactions);
    }

    @Test
    void validatesHalfOpenRangesAndExactDatabasePrecision() {
        assertThat(new StatementQuery(new PageQuery(0, 20), NOW, NOW.plusSeconds(1), null).from()).isEqualTo(NOW);
        assertThat(new StatementQuery(new PageQuery(0, 20), null, NOW, null).to()).isEqualTo(NOW);
        assertThatThrownBy(() -> new StatementQuery(new PageQuery(0, 20), NOW, NOW, null)).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new StatementQuery(new PageQuery(0, 20), NOW.plusSeconds(1), NOW, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new StatementQuery(new PageQuery(0, 20), NOW.plusNanos(1), null, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new StatementQuery(new PageQuery(0, 20), Instant.MIN, null, null))
                .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void normalizesRecipientsAndRedactsTheEventRepresentation() {
        var event = new TransactionCompleted(7L, TransactionType.TRANSFER, List.of(2L, 1L, 2L));
        assertThat(event.recipientUserIds()).containsExactly(1L, 2L);
        assertThatThrownBy(() -> event.recipientUserIds().add(3L)).isInstanceOf(UnsupportedOperationException.class);
        assertThat(event.toString()).doesNotContain("recipientUserIds", "transactionId");
        assertThatThrownBy(() -> new TransactionCompleted(0, TransactionType.DEPOSIT, List.of(1L)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TransactionCompleted(1, TransactionType.DEPOSIT, List.of(0L)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @EnumSource(TransactionType.class)
    void createsOneUnreadNotificationPerDistinctRecipientUsingTheInjectedClock(TransactionType type) {
        new CreateNotificationsService(notifications, CLOCK).deliver(new TransactionCompleted(7L, type, List.of(2L, 1L, 2L)));
        var captured = ArgumentCaptor.forClass(Notification.class);
        verify(notifications, org.mockito.Mockito.times(2)).createIfAbsent(captured.capture());
        assertThat(captured.getAllValues()).extracting(Notification::userId).containsExactly(1L, 2L);
        assertThat(captured.getAllValues()).allSatisfy(notification -> {
            assertThat(notification.id()).isNull();
            assertThat(notification.readAt()).isNull();
            assertThat(notification.createdAt()).isEqualTo(NOW);
            assertThat(notification.transactionId()).isEqualTo(7L);
            assertThat(notification.message()).startsWith("notification.").endsWith(".completed");
        });
    }

    @Test
    void listsNotificationsUsingTheAuthenticatedUserOnly() {
        when(identity.requireUserId()).thenReturn(128L);
        when(users.findById(128L)).thenReturn(Optional.of(new User(128L, "Fixture", new EmailAddress("fixture@example.com"),
                "encoded-fixture", UserRole.CUSTOMER, NOW)));
        var query = new PageQuery(0, 20);
        when(notifications.findByUserId(128L, query)).thenReturn(new PageResult<>(List.of(), 0, 20, 0));
        assertThat(new ListNotificationsService(notifications, identity, users).listOwnNotifications(query).items()).isEmpty();
        verify(notifications).findByUserId(128L, query);
    }

    @Test
    void refusesInvalidMissingOrForeignNotificationsBeforeWriting() {
        when(identity.requireUserId()).thenReturn(128L);
        var service = new MarkNotificationReadService(notifications, identity, CLOCK);
        assertThatThrownBy(() -> service.markOwnNotificationRead(0)).isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> service.markOwnNotificationRead(1)).isInstanceOf(NotificationNotFoundException.class);
        when(notifications.findById(2L)).thenReturn(Optional.of(new Notification(2L, 129L, 7L, "message", null, NOW)));
        assertThatThrownBy(() -> service.markOwnNotificationRead(2)).isInstanceOf(NotificationAccessDeniedException.class);
        verify(notifications, never()).markReadIfOwned(anyLong(), anyLong(), any());
    }

    @Test
    void avoidsRewritingAnAlreadyReadNotification() {
        when(identity.requireUserId()).thenReturn(128L);
        var read = new Notification(1L, 128L, 7L, "message", NOW, NOW);
        when(notifications.findById(1L)).thenReturn(Optional.of(read));
        assertThat(new MarkNotificationReadService(notifications, identity, CLOCK).markOwnNotificationRead(1)).isSameAs(read);
        verify(notifications, never()).markReadIfOwned(anyLong(), anyLong(), any());
    }

    @Test
    void handlesClockCorrectionsWithoutReadingBeforeCreation() {
        when(identity.requireUserId()).thenReturn(128L);
        var createdAt = NOW.plusSeconds(1);
        var unread = new Notification(1L, 128L, 7L, "message", null, createdAt);
        when(notifications.findById(1L)).thenReturn(Optional.of(unread));
        when(notifications.markReadIfOwned(1L, 128L, createdAt)).thenReturn(Optional.of(unread.markRead(createdAt)));
        assertThat(new MarkNotificationReadService(notifications, identity, CLOCK).markOwnNotificationRead(1).readAt()).isEqualTo(createdAt);
    }
}
