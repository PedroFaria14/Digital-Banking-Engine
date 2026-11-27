package com.finora.banking.application.port.out;

import com.finora.banking.domain.model.Notification;
import java.util.Optional;
import com.finora.banking.application.model.PageQuery;
import com.finora.banking.application.model.PageResult;
import java.time.Instant;

public interface NotificationRepository {

    Notification save(Notification notification);

    Optional<Notification> findById(long id);

    PageResult<Notification> findByUserId(long userId, PageQuery query);

    /** Insert-only, deduplicated by user and transaction; must not reset an existing read state. */
    void createIfAbsent(Notification notification);

    /** Atomically preserves the first read time and never updates another user's notification. */
    Optional<Notification> markReadIfOwned(long id, long userId, Instant at);
}
