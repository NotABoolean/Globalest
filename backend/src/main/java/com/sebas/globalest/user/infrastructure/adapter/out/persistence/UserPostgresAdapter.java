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

    @Override
    public boolean existsByEmail(Email email) {
        return springDataUserRepository.existsByEmail(email.value());
    }

    @Override
    public boolean existsByUsername(String username) {
        return springDataUserRepository.existsByUsername(username);
    }

    @Override
    public Optional<User> findByEmail(Email email) {
        return springDataUserRepository.findByEmail(email.value())
                .map(UserPersistenceMapper::toDomain);
    }

    @Override
    public Optional<User> findById(UUID id) {
        return springDataUserRepository.findById(id)
                .map(UserPersistenceMapper::toDomain);
    }

    @Override
    public User save(User user) {
        try {
            var savedEntity = springDataUserRepository.saveAndFlush(UserPersistenceMapper.toEntity(user));
            return UserPersistenceMapper.toDomain(savedEntity);
        } catch (DataIntegrityViolationException ex) {
            throw translateConstraintViolation(ex, user);
        }
    }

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
