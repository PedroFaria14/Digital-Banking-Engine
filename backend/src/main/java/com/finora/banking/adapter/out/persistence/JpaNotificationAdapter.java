package com.finora.banking.adapter.out.persistence;

import com.finora.banking.adapter.out.persistence.mapper.NotificationPersistenceMapper;
import com.finora.banking.adapter.out.persistence.repository.SpringDataNotificationRepository;
import com.finora.banking.application.port.out.NotificationRepository;
import com.finora.banking.domain.model.Notification;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import com.finora.banking.application.model.PageQuery;
import com.finora.banking.application.model.PageResult;
import java.sql.Timestamp;
import java.time.Instant;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;

@Repository
@Transactional(readOnly = true)
public class JpaNotificationAdapter implements NotificationRepository {

    private final SpringDataNotificationRepository repository;
    private final JdbcTemplate jdbc;

    public JpaNotificationAdapter(SpringDataNotificationRepository repository, JdbcTemplate jdbc) {
        this.repository = repository;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public Notification save(Notification notification) {
        return NotificationPersistenceMapper.toDomain(repository.saveAndFlush(NotificationPersistenceMapper.toEntity(notification)));
    }

    @Override
    public Optional<Notification> findById(long id) {
        return repository.findById(id).map(NotificationPersistenceMapper::toDomain);
    }

    @Override
    public PageResult<Notification> findByUserId(long userId, PageQuery query) {
        var page = repository.findByUserId(userId, PageRequest.of(query.page(), query.size(),
                Sort.by(Sort.Direction.DESC, "createdAt", "id")));
        return new PageResult<>(page.getContent().stream().map(NotificationPersistenceMapper::toDomain).toList(),
                query.page(), query.size(), page.getTotalElements());
    }

    @Override
    @Transactional
    public void createIfAbsent(Notification notification) {
        if (notification.id() != null || notification.readAt() != null) {
            throw new IllegalArgumentException("Only new unread notifications can be inserted");
        }
        jdbc.update("""
                INSERT INTO banking.notifications(user_id, transaction_id, message, created_at)
                VALUES (?, ?, ?, ?) ON CONFLICT (user_id, transaction_id) DO NOTHING
                """, notification.userId(), notification.transactionId(), notification.message(), Timestamp.from(notification.createdAt()));
    }

    @Override
    @Transactional
    public Optional<Notification> markReadIfOwned(long id, long userId, Instant at) {
        var rows = jdbc.query("""
                UPDATE banking.notifications
                SET read_at = COALESCE(read_at, GREATEST(?::timestamptz, created_at))
                WHERE id = ? AND user_id = ?
                RETURNING id, user_id, transaction_id, message, read_at, created_at
                """, (result, row) -> {
            Timestamp readAt = result.getTimestamp("read_at");
            return new Notification(result.getLong("id"), result.getLong("user_id"), result.getLong("transaction_id"),
                    result.getString("message"), readAt == null ? null : readAt.toInstant(), result.getTimestamp("created_at").toInstant());
        }, Timestamp.from(at), id, userId);
        return rows.stream().findFirst();
    }
}
