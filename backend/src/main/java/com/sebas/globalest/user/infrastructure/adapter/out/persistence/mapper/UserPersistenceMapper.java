package com.sebas.globalest.user.infrastructure.adapter.out.persistence.mapper;

import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.infrastructure.adapter.out.persistence.entity.UserJpaEntity;

/**
 * Qué es: el traductor entre User (dominio) y UserJpaEntity (tabla).
 *
 * <p>Para qué sirve: mantiene separadas las reglas del negocio y la base de datos.
 *
 * <p>Por dentro: copia campo a campo. Al volver de la base de datos pasa por el constructor de User,
 * así que los datos leídos también se validan.
 */
public final class UserPersistenceMapper {

    private UserPersistenceMapper() {
    }

    // toEntity, se nutre de User y UserJpaEntity para enviar (UserJpaEntity) a -> UserPostgresAdapter.save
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
                user.getCompanyName(),
                user.getPhoto(),
                user.getCreatedOn(),
                user.getUpdatedOn()
        );
    }

    // toDomain, se nutre de UserJpaEntity, Email y PasswordHash para enviar (User) a -> UserPostgresAdapter (findByEmail, findById y save)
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
                entity.getCompanyName(),
                entity.getPhoto(),
                entity.getCreatedOn(),
                entity.getUpdatedOn()
        );
    }
}
