package com.sebas.globalest.user.infrastructure.adapter.out.persistence;

import com.sebas.globalest.user.domain.exception.DuplicateCompanyNameException;
import com.sebas.globalest.user.domain.exception.DuplicateEmailException;
import com.sebas.globalest.user.domain.exception.DuplicateUsernameException;
import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import com.sebas.globalest.user.infrastructure.adapter.out.persistence.mapper.UserPersistenceMapper;
import com.sebas.globalest.user.infrastructure.adapter.out.persistence.repository.SpringDataUserRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Qué es: la pieza que guarda y busca usuarios en PostgreSQL.
 *
 * <p>Para qué sirve: cumple lo que pide UserRepository, de modo que el dominio no sabe nada de la base
 * de datos.
 *
 * <p>Por dentro: convierte entre User (dominio) y UserJpaEntity (tabla), y traduce los errores de
 * PostgreSQL a excepciones que el resto del programa entiende.
 */
@Repository
public class UserPostgresAdapter implements UserRepository {

    // Nombres de las restricciones UNIQUE de la tabla users. Deben coincidir con los de las
    // migraciones: por ellos sabemos qué dato estaba repetido.
    private static final String UK_USERS_EMAIL = "uk_users_email";
    private static final String UK_USERS_USERNAME = "uk_users_username";
    private static final String UK_USERS_COMPANY_NAME = "uk_users_company_name";

    private final SpringDataUserRepository springDataUserRepository;

    public UserPostgresAdapter(SpringDataUserRepository springDataUserRepository) {
        this.springDataUserRepository = springDataUserRepository;
    }

    // findByEmail, se nutre de Email, SpringDataUserRepository y UserPersistenceMapper para enviar (Optional<User>) a -> LoginService (vía UserRepository)
    @Override
    public Optional<User> findByEmail(Email email) {
        return springDataUserRepository.findByEmail(email.value())
                .map(UserPersistenceMapper::toDomain);
    }

    // findByUsernameIgnoreCase, se nutre de String, SpringDataUserRepository y UserPersistenceMapper para enviar (Optional<User>) a -> LoginService (vía UserRepository)
    @Override
    public Optional<User> findByUsernameIgnoreCase(String username) {
        return springDataUserRepository.findByUsernameIgnoreCase(username)
                .map(UserPersistenceMapper::toDomain);
    }

    // findById, se nutre de UUID, SpringDataUserRepository y UserPersistenceMapper para enviar (Optional<User>) a -> GetUserProfileService y RefreshTokenService (vía UserRepository)
    @Override
    public Optional<User> findById(UUID id) {
        return springDataUserRepository.findById(id)
                .map(UserPersistenceMapper::toDomain);
    }

    // save, se nutre de User, UserPersistenceMapper y SpringDataUserRepository para enviar (User) a -> RegisterUserService (vía UserRepository)
    @Override
    public User save(User user) {
        try {
            // saveAndFlush manda el INSERT ahora mismo. Con save a secas, el error de "repetido"
            // podría saltar más tarde, fuera de este try.
            var savedEntity = springDataUserRepository.saveAndFlush(UserPersistenceMapper.toEntity(user));
            return UserPersistenceMapper.toDomain(savedEntity);
        } catch (DataIntegrityViolationException ex) {
            throw translateConstraintViolation(ex, user);
        }
    }

    /**
     * Convierte el error técnico de PostgreSQL en uno con significado, como "ese correo ya existe".
     * Busca el nombre de la restricción en la cadena de errores y, si no aparece, en el texto del
     * mensaje. Si no lo reconoce, devuelve el error original sin ocultarlo.
     */
    // translateConstraintViolation, se nutre de DataIntegrityViolationException (ConstraintViolationException), User y matchConstraint para enviar (RuntimeException) a -> UserPostgresAdapter.save
    private RuntimeException translateConstraintViolation(DataIntegrityViolationException ex, User user) {
        Throwable current = ex;
        while (current != null) {
            if (current instanceof ConstraintViolationException cve && cve.getConstraintName() != null) {
                var matched = matchConstraint(cve.getConstraintName(), user);
                if (matched != null) {
                    return matched;
                }
            }
            current = current.getCause();
        }

        Throwable rootCause = ex.getMostSpecificCause();
        String message = rootCause.getMessage();
        if (message != null) {
            var matched = matchConstraint(message, user);
            if (matched != null) {
                return matched;
            }
        }

        return ex;
    }

    /**
     * Mira qué restricción saltó y devuelve su excepción. Devuelve null si no es ninguna de las
     * conocidas.
     */
    // matchConstraint, se nutre de String, User y UK_USERS_EMAIL/UK_USERS_USERNAME/UK_USERS_COMPANY_NAME para enviar (RuntimeException) a -> UserPostgresAdapter.translateConstraintViolation
    private RuntimeException matchConstraint(String text, User user) {
        String normalized = text.toLowerCase(Locale.ROOT);
        if (normalized.contains(UK_USERS_EMAIL)) {
            return new DuplicateEmailException(
                    "Ya existe un usuario registrado con el correo: " + user.getEmail().value()
            );
        }
        if (normalized.contains(UK_USERS_USERNAME)) {
            return new DuplicateUsernameException(
                    "Ya existe un usuario registrado con el nombre de usuario: " + user.getUsername()
            );
        }
        if (normalized.contains(UK_USERS_COMPANY_NAME)) {
            return new DuplicateCompanyNameException(
                    "Ya existe una empresa registrada con el nombre: " + user.getCompanyName()
            );
        }
        return null;
    }
}
