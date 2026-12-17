package com.sebas.globalest.user.infrastructure.adapter.out.persistence.mapper;

import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.infrastructure.adapter.out.persistence.entity.UserJpaEntity;

public final class UserPersistenceMapper {

    private UserPersistenceMapper() {
    }

    public static UserJpaEntity toEntity(User user) {
        if (user == null) {
            return null;
        }
        return new UserJpaEntity(
                user.getId(),
                user.getUsername(),
                user.getFirstName(),
                user.getLastName(),
                user.getSecondLastName(),
                user.getEmail().value(),
                user.getPasswordHash().value(),
                user.getRole(),
                user.getRememberToken(),
                user.getCreatedOn(),
                user.getUpdatedOn()
        );
    }

    public static User toDomain(UserJpaEntity entity) {
        if (entity == null) {
            return null;
        }
        return new User(
                entity.getId(),
                entity.getUsername(),
                entity.getFirstName(),
                entity.getLastName(),
                entity.getSecondLastName(),
                new Email(entity.getEmail()),
                new PasswordHash(entity.getPasswordHash()),
                entity.getRole(),
                entity.getRememberToken(),
                entity.getCreatedOn(),
                entity.getUpdatedOn()
        );
    }
}
