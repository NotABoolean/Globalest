package com.sebas.globalest.user.infrastructure.adapter.out.persistence.entity;

import com.sebas.globalest.user.domain.model.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: la fotografía de una fila de la tabla users.
 *
 * <p>Para qué sirve: le dice a Hibernate qué campo de Java va en qué columna.
 *
 * <p>Por dentro: está separada de User a propósito: si cambia la tabla, las reglas del negocio no se
 * enteran. Las tablas las crean las migraciones de Flyway; Hibernate solo comprueba que columnas y
 * campos encajen.
 */
@Entity
@Table(
        name = "users",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_users_email", columnNames = "email"),
                @UniqueConstraint(name = "uk_users_username", columnNames = "username"),
                @UniqueConstraint(name = "uk_users_company_name", columnNames = "company_name")
        }
)
public class UserJpaEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Version
    @Column(nullable = false)
    // Número que sube en cada cambio. Si dos personas editan la misma fila a la vez, el segundo
    // guardado falla en lugar de borrar lo que hizo el primero.
    private Long version;

    @Column(nullable = false, length = 50)
    private String username;

    @Column(name = "first_name", nullable = false, length = 100)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    private String lastName;

    @Column(name = "second_last_name", length = 100)
    private String secondLastName;

    @Column(nullable = false, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false, length = 255)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private Role role;

    @Column(name = "company_name", length = 150)
    private String companyName;

    @Column(length = 64)
    private String photo;

    @Column(name = "created_on", nullable = false, updatable = false)
    private Instant createdOn;

    @Column(name = "updated_on", nullable = false)
    private Instant updatedOn;

    // Hibernate necesita este constructor vacío para crear el objeto antes de rellenarlo.
    protected UserJpaEntity() {
    }

    public UserJpaEntity(
            UUID id,
            String username,
            String firstName,
            String lastName,
            String secondLastName,
            String email,
            String passwordHash,
            Role role,
            String companyName,
            String photo,
            Instant createdOn,
            Instant updatedOn
    ) {
        this.id = id;
        this.username = username;
        this.firstName = firstName;
        this.lastName = lastName;
        this.secondLastName = secondLastName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.companyName = companyName;
        this.photo = photo;
        this.createdOn = createdOn;
        this.updatedOn = updatedOn;
    }

    /**
     * Copia los datos que pueden cambiar. Se hace sobre la fila ya leída, porque así Hibernate sabe que
     * es un UPDATE y sube la versión. El id, el tipo de cuenta y la fecha de alta no cambian nunca.
     */
    public void copyEditableFrom(UserJpaEntity other) {
        this.username = other.username;
        this.firstName = other.firstName;
        this.lastName = other.lastName;
        this.secondLastName = other.secondLastName;
        this.email = other.email;
        this.passwordHash = other.passwordHash;
        this.companyName = other.companyName;
        this.photo = other.photo;
        this.updatedOn = other.updatedOn;
    }

    public UUID getId() {
        return id;
    }

    public Long getVersion() {
        return version;
    }

    public String getUsername() {
        return username;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getSecondLastName() {
        return secondLastName;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public String getCompanyName() {
        return companyName;
    }

    public String getPhoto() {
        return photo;
    }

    public Instant getCreatedOn() {
        return createdOn;
    }

    public Instant getUpdatedOn() {
        return updatedOn;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof UserJpaEntity other)) return false;
        return id != null && Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
