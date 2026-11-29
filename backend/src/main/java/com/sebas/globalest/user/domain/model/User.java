package com.sebas.globalest.user.domain.model;

import java.math.BigInteger;
import java.time.Instant;
import java.util.Objects;

public class User {
    final private BigInteger id;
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

    public User(BigInteger id, String username, String firstName,
                String lastName, String secondLastName, Email email,
                Password password, Role role, String rememberToken,
                Instant createdOn, Instant updatedOn) {

        if (id.equals(BigInteger.ZERO) || username.isEmpty()  ||
                firstName.isEmpty() ||
                lastName.isEmpty() ||
                role == null)
        {
            throw new IllegalArgumentException();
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
    public boolean equals(Object o) {
        if (!(o instanceof User user)) return false;
        return Objects.equals(id, user.id) && Objects.equals(username, user.username) && Objects.equals(firstName, user.firstName) && Objects.equals(lastName, user.lastName) && Objects.equals(secondLastName, user.secondLastName) && Objects.equals(email, user.email) && Objects.equals(password, user.password) && role == user.role && Objects.equals(rememberToken, user.rememberToken) && Objects.equals(createdOn, user.createdOn) && Objects.equals(updatedOn, user.updatedOn);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, username, firstName, lastName, secondLastName, email, password, role, rememberToken, createdOn, updatedOn);
    }
}
