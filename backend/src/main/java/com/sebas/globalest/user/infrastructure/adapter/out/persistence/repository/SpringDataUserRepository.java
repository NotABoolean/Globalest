package com.sebas.globalest.user.infrastructure.adapter.out.persistence.repository;

import com.sebas.globalest.user.infrastructure.adapter.out.persistence.entity.UserJpaEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface SpringDataUserRepository extends JpaRepository<UserJpaEntity, UUID> {
    boolean existsByEmail(String email);
    boolean existsByUsername(String username);
    Optional<UserJpaEntity> findByEmail(String email);
}
