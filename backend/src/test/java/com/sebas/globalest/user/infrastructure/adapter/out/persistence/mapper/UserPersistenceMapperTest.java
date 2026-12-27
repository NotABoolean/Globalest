package com.sebas.globalest.user.infrastructure.adapter.out.persistence.mapper;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.Role;
import com.sebas.globalest.user.domain.model.User;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class UserPersistenceMapperTest {

    @Test
    @DisplayName("Ida y vuelta (User -> UserJpaEntity -> User) debe conservar todos los campos incluyendo opcionales")
    void shouldPreserveAllFieldsOnRoundTrip() {
        UUID id = UuidV7.generate();
        Instant createdOn = Instant.parse("2026-12-17T09:00:00Z");
        Instant updatedOn = Instant.parse("2026-12-17T09:30:00Z");
        var original = new User(
                id,
                "sebas_travel",
                "Sebastián",
                "Tovar",
                "García",
                new Email("sebas@globalest.com"),
                new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$fakehash"),
                Role.TRAVELER,
                null,
                "0193f0a0-0000-7000-8000-000000000001.jpg",
                createdOn,
                updatedOn
        );

        var entity = UserPersistenceMapper.toEntity(original);
        var mapped = UserPersistenceMapper.toDomain(entity);

        assertThat(entity).isNotNull();
        assertThat(entity.getVersion()).isNull();
        assertThat(mapped).isNotNull();
        assertThat(mapped).isEqualTo(original);
        assertThat(mapped.getId()).isEqualTo(original.getId());
        assertThat(mapped.getUsername()).isEqualTo(original.getUsername());
        assertThat(mapped.getFirstName()).isEqualTo(original.getFirstName());
        assertThat(mapped.getLastName()).isEqualTo(original.getLastName());
        assertThat(mapped.getSecondLastName()).isEqualTo(original.getSecondLastName());
        assertThat(mapped.getEmail()).isEqualTo(original.getEmail());
        assertThat(mapped.getPasswordHash()).isEqualTo(original.getPasswordHash());
        assertThat(mapped.getRole()).isEqualTo(original.getRole());
        assertThat(mapped.getCompanyName()).isNull();
        assertThat(mapped.getPhoto()).isEqualTo(original.getPhoto());
        assertThat(mapped.getCreatedOn()).isEqualTo(original.getCreatedOn());
        assertThat(mapped.getUpdatedOn()).isEqualTo(original.getUpdatedOn());
    }

    @Test
    @DisplayName("Ida y vuelta debe conservar secondLastName nulo y companyName de una cuenta COMPANY")
    void shouldPreserveNullOptionalFieldsOnRoundTrip() {
        Instant now = Instant.parse("2026-12-17T09:00:00Z");
        var original = new User(
                UuidV7.generate(),
                "agency_pro",
                "Global",
                "Tours",
                null,
                new Email("agency@globalest.com"),
                new PasswordHash("$argon2id$v=19$m=16384,t=2,p=1$otherhash"),
                Role.COMPANY,
                "Global Tours S.L.",
                null,
                now,
                now
        );

        var entity = UserPersistenceMapper.toEntity(original);
        var mapped = UserPersistenceMapper.toDomain(entity);

        assertThat(mapped).isNotNull();
        assertThat(mapped.getSecondLastName()).isNull();
        assertThat(mapped.getRole()).isEqualTo(Role.COMPANY);
        assertThat(entity.getCompanyName()).isEqualTo("global tours s.l.");
        assertThat(mapped.getCompanyName()).isEqualTo("global tours s.l.");
    }

    @Test
    @DisplayName("Debe devolver null de forma segura cuando la entrada sea null")
    void shouldReturnNullWhenInputIsNull() {
        assertThat(UserPersistenceMapper.toEntity(null)).isNull();
        assertThat(UserPersistenceMapper.toDomain(null)).isNull();
    }
}
