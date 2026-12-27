package com.sebas.globalest.user.infrastructure.adapter.out.persistence.repository;

import com.sebas.globalest.user.infrastructure.adapter.out.persistence.entity.UserJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: las consultas a la tabla users.
 *
 * <p>Para qué sirve: evita escribir SQL para las búsquedas sencillas.
 *
 * <p>Por dentro: Spring lee el nombre del método y crea la consulta: findByEmail se convierte en
 * "busca donde email sea...".
 */
public interface SpringDataUserRepository extends JpaRepository<UserJpaEntity, UUID> {
    Optional<UserJpaEntity> findByEmail(String email);
    Optional<UserJpaEntity> findByUsernameIgnoreCase(String username);
}
