package com.finora.banking.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class NotificationTest {

    @Test
    void marksANotificationReadWithoutMutatingTheOriginalOrChangingTheFirstReadTime() {
        Notification unread = Notification.unread(1L, 2L, "Operation completed", Instant.EPOCH);
        Notification read = unread.markRead(Instant.EPOCH.plusSeconds(1));
        assertThat(unread.readAt()).isNull();
        assertThat(read.readAt()).isEqualTo(Instant.EPOCH.plusSeconds(1));
        assertThat(read.markRead(Instant.EPOCH.plusSeconds(2))).isSameAs(read);
        assertThat(read.toString()).doesNotContain("Operation completed");
    }

    @Test
    void rejectsReadTimeBeforeCreationAndBlankMessages() {
        Notification notification = Notification.unread(1L, 2L, "Operation completed", Instant.EPOCH);
        assertThatThrownBy(() -> notification.markRead(Instant.EPOCH.minusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> Notification.unread(1L, 2L, " ", Instant.EPOCH))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
