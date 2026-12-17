package com.sebas.globalest.user.domain.model;

import com.sebas.globalest.shared.domain.UuidV7;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

public class User {
    private final UUID id;
    private String username;
    private String firstName;
    private String lastName;
    private String secondLastName;
    private Email email;
    private PasswordHash passwordHash;
    private Role role;
    private String rememberToken;
    private final Instant createdOn;
    private Instant updatedOn;

    public User(UUID id, String username, String firstName,
                String lastName, String secondLastName, Email email,
                PasswordHash passwordHash, Role role, String rememberToken,
                Instant createdOn, Instant updatedOn) {

        if (id == null ||
                username == null || username.isBlank() ||
                firstName == null || firstName.isBlank() ||
                lastName == null || lastName.isBlank() ||
                email == null ||
                passwordHash == null ||
                role == null ||
                createdOn == null ||
                updatedOn == null) {
            throw new IllegalArgumentException("Los campos obligatorios del usuario no pueden ser nulos ni estar vacíos.");
        }

        this.id = id;
        this.username = username.strip();
        this.firstName = firstName.strip();
        this.lastName = lastName.strip();
        this.secondLastName = (secondLastName == null || secondLastName.isBlank()) ? null : secondLastName.strip();
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.rememberToken = rememberToken;
        this.createdOn = createdOn;
        this.updatedOn = updatedOn;
    }

    // register, se nutre de UuidV7, Email, PasswordHash, Role e Instant para enviar (User) a -> RegisterUserService
    public static User register(String username, String firstName,
                                String lastName, String secondLastName,
                                Email email, PasswordHash passwordHash,
                                Role role, Instant now) {
        return new User(
                UuidV7.generate(),
                username,
                firstName,
                lastName,
                secondLastName,
                email,
                passwordHash,
                role,
                null,
                now,
                now
        );
    }

    public UUID getId() {
        return id;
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

    public Email getEmail() {
        return email;
    }

    public PasswordHash getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    public String getRememberToken() {
        return rememberToken;
    }

    public Instant getCreatedOn() {
        return createdOn;
    }

    public Instant getUpdatedOn() {
        return updatedOn;
    }

    // changeEmail, se nutre de String (rawEmail) y Email para enviar (void / muta this.email) a -> consumidores del dominio User (verificado en UserTest)
    public void changeEmail(String rawEmail) {
        this.email = new Email(rawEmail);
    }

    // changePassword, se nutre de PasswordHash para enviar (void / muta this.passwordHash) a -> consumidores del dominio User (método de actualización de contraseña)
    public void changePassword(PasswordHash passwordHash) {
        if (passwordHash == null) {
            throw new IllegalArgumentException("El hash de la contraseña no puede ser nulo.");
        }
        this.passwordHash = passwordHash;
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof User user)) return false;
        return Objects.equals(id, user.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}
