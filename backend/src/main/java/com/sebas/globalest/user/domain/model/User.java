package com.sebas.globalest.user.domain.model;

import com.sebas.globalest.shared.domain.UuidV7;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: un usuario de Globalest, con sus datos y sus reglas.
 *
 * <p>Para qué sirve: es imposible tener en memoria un usuario incorrecto: si falta algo obligatorio,
 * el constructor lanza un error y el objeto no llega a existir.
 *
 * <p>Por dentro: es Java puro, sin Spring ni base de datos. Todo pasa por el mismo constructor, tanto
 * al registrar a alguien como al leerlo de PostgreSQL, así que las reglas se aplican siempre.
 */
public class User {
    private final UUID id;
    private String username;
    private String firstName;
    private String lastName;
    private String secondLastName;
    private Email email;
    private PasswordHash passwordHash;
    private Role role;
    private final Instant createdOn;
    private Instant updatedOn;

    public User(UUID id, String username, String firstName,
                String lastName, String secondLastName, Email email,
                PasswordHash passwordHash, Role role,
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
        this.createdOn = createdOn;
        this.updatedOn = updatedOn;
    }

    /**
     * Crea un usuario nuevo: le pone un id y usa la misma fecha como creación y última modificación.
     * El constructor se reserva para cuando el usuario ya existe y solo lo estamos leyendo.
     */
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

    public Instant getCreatedOn() {
        return createdOn;
    }

    public Instant getUpdatedOn() {
        return updatedOn;
    }

    /**
     * Cambia el correo. La validación la hace Email al crearse.
     */
    // changeEmail, se nutre de String (rawEmail) y Email para enviar (void / muta this.email) a -> consumidores del dominio User (verificado en UserTest)
    public void changeEmail(String rawEmail) {
        this.email = new Email(rawEmail);
    }

    /**
     * Cambia la contraseña. Solo acepta un hash, así que aquí nunca entra la contraseña real.
     */
    // changePassword, se nutre de PasswordHash para enviar (void / muta this.passwordHash) a -> consumidores del dominio User (método de actualización de contraseña)
    public void changePassword(PasswordHash passwordHash) {
        if (passwordHash == null) {
            throw new IllegalArgumentException("El hash de la contraseña no puede ser nulo.");
        }
        this.passwordHash = passwordHash;
    }

    /**
     * Dos usuarios son el mismo si tienen el mismo id, aunque hayan cambiado de correo o de nombre.
     */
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
