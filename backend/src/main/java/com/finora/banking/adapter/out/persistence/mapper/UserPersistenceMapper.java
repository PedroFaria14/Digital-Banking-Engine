package com.finora.banking.adapter.out.persistence.mapper;

import com.finora.banking.adapter.out.persistence.entity.UserEntity;
import com.finora.banking.domain.model.EmailAddress;
import com.finora.banking.domain.model.User;

public final class UserPersistenceMapper {

    private UserPersistenceMapper() {}

    public static UserEntity toEntity(User user) {
        return new UserEntity(user.id(), user.name(), user.email().value(), user.passwordHash(), user.role(), user.createdAt());
    }

    public static User toDomain(UserEntity entity) {
        return new User(entity.getId(), entity.getName(), new EmailAddress(entity.getEmail()),
                entity.getPasswordHash(), entity.getRole(), entity.getCreatedAt());
    }
}
