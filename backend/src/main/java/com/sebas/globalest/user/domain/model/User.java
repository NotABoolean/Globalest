package com.sebas.globalest.user.domain.model;

import com.sebas.globalest.shared.domain.UuidV7;

import java.text.Normalizer;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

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
    public static final int MAX_COMPANY_NAME_LENGTH = 150;
    // La foto es el nombre de un archivo nuestro, nunca una dirección de otra web.
    private static final Pattern PHOTO_FILENAME = Pattern.compile("^[0-9a-f-]{36}\\.(png|jpg)$");

    private final UUID id;
    private final String username;
    private final String firstName;
    private final String lastName;
    private final String secondLastName;
    private final Email email;
    private final PasswordHash passwordHash;
    private final Role role;
    private final String companyName;
    private final String photo;
    private final Instant createdOn;
    private final Instant updatedOn;

    public User(UUID id, String username, String firstName,
                String lastName, String secondLastName, Email email,
                PasswordHash passwordHash, Role role, String companyName, String photo,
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
        if (photo != null && !PHOTO_FILENAME.matcher(photo).matches()) {
            throw new IllegalArgumentException("La foto de perfil no es válida.");
        }

        this.id = id;
        this.username = username.strip();
        this.firstName = firstName.strip();
        this.lastName = lastName.strip();
        this.secondLastName = (secondLastName == null || secondLastName.isBlank()) ? null : secondLastName.strip();
        this.email = email;
        this.passwordHash = passwordHash;
        this.role = role;
        this.companyName = normalizeCompanyName(role, companyName);
        this.photo = photo;
        this.createdOn = createdOn;
        this.updatedOn = updatedOn;
    }

    /**
     * Decide qué nombre de empresa se guarda según el tipo de cuenta: una empresa está obligada a
     * tener nombre y un viajero no puede tenerlo (se guarda null).
     */
    // normalizeCompanyName, se nutre de Role y String (companyName) para enviar (String normalizado o null) a -> constructor de User
    // Invariante: una cuenta COMPANY siempre tiene nombre comercial; una cuenta TRAVELER nunca lo tiene.
    private static String normalizeCompanyName(Role role, String companyName) {
        String sanitized = sanitizeCompanyName(companyName);
        boolean blank = sanitized.isEmpty();
        return switch (role) {
            case COMPANY -> {
                if (blank) {
                    throw new IllegalArgumentException("El nombre de la empresa es obligatorio para cuentas de tipo COMPANY.");
                }
                if (sanitized.length() > MAX_COMPANY_NAME_LENGTH) {
                    throw new IllegalArgumentException(
                            "El nombre de la empresa no puede superar " + MAX_COMPANY_NAME_LENGTH + " caracteres.");
                }
                yield sanitized;
            }
            case TRAVELER -> {
                if (!blank) {
                    throw new IllegalArgumentException("Solo las cuentas de tipo COMPANY pueden tener nombre de empresa.");
                }
                yield null;
            }
        };
    }

    /**
     * Limpia el nombre de la empresa para que todas sus variantes acaben siendo el mismo texto.
     * Ejemplo: "Llama", "  LLAMA " y "llama" se guardan siempre como "llama".
     *
     * <p>Va en cuatro pasos: quita caracteres invisibles; une letras que se ven igual pero se guardan
     * distinto; deja un solo espacio donde haya varios; y lo pasa a minúsculas.
     *
     * <p>Este método no busca repetidos. Solo consigue que dos nombres iguales se escriban igual;
     * quien prohíbe el segundo es PostgreSQL (restricción uk_users_company_name, migración V8). Si
     * cambias los pasos de aquí, los nombres ya guardados necesitarán una migración nueva. Las tildes
     * sí cuentan: "llama" y "llamá" son nombres distintos.
     */
    private static String sanitizeCompanyName(String companyName) {
        if (companyName == null) {
            return "";
        }
        // Cf son caracteres que no se ven, como el espacio de ancho cero. Sin esto, alguien podría
        // colar un segundo "llama" idéntico a la vista.
        String withoutInvisibleChars = companyName.replaceAll("\\p{Cf}+", "");
        return Normalizer.normalize(withoutInvisibleChars, Normalizer.Form.NFKC)
                .replaceAll("[\\s\\p{Z}\\p{Cc}]+", " ")
                .strip()
                // Locale.ROOT: minúsculas iguales en cualquier servidor, sin depender de su idioma.
                .toLowerCase(Locale.ROOT);
    }

    /**
     * Crea un usuario nuevo: le pone un id y usa la misma fecha como creación y última modificación.
     * El constructor se reserva para cuando el usuario ya existe y solo lo estamos leyendo.
     */
    // register, se nutre de UuidV7, Email, PasswordHash, Role e Instant para enviar (User) a -> RegisterUserService
    public static User register(String username, String firstName,
                                String lastName, String secondLastName,
                                Email email, PasswordHash passwordHash,
                                Role role, String companyName, Instant now) {
        return new User(
                UuidV7.generate(),
                username,
                firstName,
                lastName,
                secondLastName,
                email,
                passwordHash,
                role,
                companyName,
                null,
                now,
                now
        );
    }

    /**
     * El mismo usuario con otros datos. Devuelve uno nuevo en vez de cambiar este: así vuelve a pasar por
     * el constructor y se le aplican las mismas reglas que al registrarse.
     */
    // withProfile, se nutre de los datos editables, Email e Instant para enviar (User) a -> UpdateProfileService
    public User withProfile(String username, String firstName, String lastName, String secondLastName,
                            Email email, String companyName, Instant now) {
        return new User(id, username, firstName, lastName, secondLastName, email, passwordHash, role,
                companyName, photo, createdOn, now);
    }

    /**
     * El mismo usuario con otra contraseña. Solo acepta un hash, así que aquí nunca entra la real.
     */
    // withPassword, se nutre de PasswordHash e Instant para enviar (User) a -> ChangePasswordService
    public User withPassword(PasswordHash passwordHash, Instant now) {
        return new User(id, username, firstName, lastName, secondLastName, email, passwordHash, role,
                companyName, photo, createdOn, now);
    }

    /**
     * El mismo usuario con otra foto, o sin ella si es null.
     */
    // withPhoto, se nutre de String (nombre de archivo) e Instant para enviar (User) a -> ProfilePhotoService
    public User withPhoto(String photo, Instant now) {
        return new User(id, username, firstName, lastName, secondLastName, email, passwordHash, role,
                companyName, photo, createdOn, now);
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
