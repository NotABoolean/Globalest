package com.sebas.globalest.user.infrastructure.adapter.out.persistence;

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

@Repository
public class UserPostgresAdapter implements UserRepository {

    private static final String UK_USERS_EMAIL = "uk_users_email";
    private static final String UK_USERS_USERNAME = "uk_users_username";

    private final SpringDataUserRepository springDataUserRepository;

    public UserPostgresAdapter(SpringDataUserRepository springDataUserRepository) {
        this.springDataUserRepository = springDataUserRepository;
    }

    // existsByEmail, se nutre de Email y SpringDataUserRepository para enviar (boolean) a -> RegisterUserService (vía UserRepository)
    @Override
    public boolean existsByEmail(Email email) {
        return springDataUserRepository.existsByEmail(email.value());
    }

    // existsByUsername, se nutre de String (username) y SpringDataUserRepository para enviar (boolean) a -> RegisterUserService (vía UserRepository)
    @Override
    public boolean existsByUsername(String username) {
        return springDataUserRepository.existsByUsername(username);
    }

    // findByEmail, se nutre de Email, SpringDataUserRepository y UserPersistenceMapper para enviar (Optional<User>) a -> LoginService (vía UserRepository)
    @Override
    public Optional<User> findByEmail(Email email) {
        return springDataUserRepository.findByEmail(email.value())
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
            var savedEntity = springDataUserRepository.saveAndFlush(UserPersistenceMapper.toEntity(user));
            return UserPersistenceMapper.toDomain(savedEntity);
        } catch (DataIntegrityViolationException ex) {
            throw translateConstraintViolation(ex, user);
        }
    }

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

    // matchConstraint, se nutre de String, User y UK_USERS_EMAIL/UK_USERS_USERNAME para enviar (RuntimeException) a -> UserPostgresAdapter.translateConstraintViolation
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
        return null;
    }
}
