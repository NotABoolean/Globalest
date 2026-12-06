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
    private Password password;
    private Role role;
    private String rememberToken;
    private Instant createdOn;
    private Instant updatedOn;

    public User(UUID id, String username, String firstName,
                String lastName, String secondLastName, Email email,
                Password password, Role role, String rememberToken,
                Instant createdOn, Instant updatedOn) {

        if (id == null ||
                username == null || username.isBlank() ||
                firstName == null || firstName.isBlank() ||
                lastName == null || lastName.isBlank() ||
                role == null) {
            throw new IllegalArgumentException("Los campos obligatorios del usuario no pueden ser nulos ni estar vacíos.");
        }

        this.id = id;
        this.username = username;
        this.firstName = firstName;
        this.lastName = lastName;
        this.secondLastName = secondLastName;
        this.email = email;
        this.password = password;
        this.role = role;
        this.rememberToken = rememberToken;
        this.createdOn = createdOn;
        this.updatedOn = updatedOn;
    }

    public User(String username, String firstName,
                String lastName, String secondLastName, Email email,
                Password password, Role role, String rememberToken,
                Instant createdOn, Instant updatedOn) {
        this(UuidV7.generate(), username, firstName, lastName, secondLastName,
                email, password, role, rememberToken, createdOn, updatedOn);
    }

    public UUID getId() {
        return id;
    }

    public Email getEmail() {
        return email;
    }

    public void setEmail(Email email) {
        this.email = Objects.requireNonNull(email, "El correo electrónico no puede ser nulo.");
    }

    public void changeEmail(String rawEmail) {
        this.email = new Email(rawEmail);
    }

    public Password getPassword() {
        return password;
    }

    public void changePassword(Password password) {
        this.password = Objects.requireNonNull(password, "La contraseña no puede estar vacía. ");
    }

    @Override
    public boolean equals(Object o)
    {
        if (!(o instanceof User user)) return false;
        return Objects.equals(id, user.id) &&
                Objects.equals(username, user.username) &&
                Objects.equals(email, user.email);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, username, firstName, lastName, secondLastName, email, password, role, rememberToken, createdOn, updatedOn);
    }
}
