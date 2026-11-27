package com.finora.banking.adapter.out.persistence.mapper;

import com.finora.banking.adapter.out.persistence.entity.NotificationEntity;
import com.finora.banking.domain.model.Notification;

public final class NotificationPersistenceMapper {

    private NotificationPersistenceMapper() {}

    public static NotificationEntity toEntity(Notification notification) {
        return new NotificationEntity(notification.id(), notification.userId(), notification.transactionId(),
                notification.message(), notification.readAt(), notification.createdAt());
    }

    public static Notification toDomain(NotificationEntity entity) {
        return new Notification(entity.getId(), entity.getUserId(), entity.getTransactionId(), entity.getMessage(),
                entity.getReadAt(), entity.getCreatedAt());
    }
}
