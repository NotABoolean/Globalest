package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.exception.DuplicateEmailException;
import com.sebas.globalest.user.domain.exception.DuplicateUsernameException;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.RegisterUserCommand;
import com.sebas.globalest.user.domain.port.in.RegisterUserUseCase;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

@Service
public class RegisterUserService implements RegisterUserUseCase {

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final Clock clock;

    public RegisterUserService(UserRepository userRepository, PasswordHasher passwordHasher, Clock clock) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.clock = clock;
    }

    // register, se nutre de RegisterUserCommand, UserRepository, PasswordHasher, Clock y User.register para enviar (User) a -> UserController (vía RegisterUserUseCase)
    @Override
    @Transactional
    public User register(RegisterUserCommand command) {
        Objects.requireNonNull(command, "El comando de registro no puede ser nulo.");
        Objects.requireNonNull(command.email(), "El correo electrónico no puede ser nulo.");
        Objects.requireNonNull(command.rawPassword(), "La contraseña no puede ser nula.");

        String normalizedUsername = command.username() != null ? command.username().strip() : null;

        if (userRepository.existsByEmail(command.email())) {
            throw new DuplicateEmailException(
                    "Ya existe un usuario registrado con el correo: " + command.email().value()
            );
        }

        if (normalizedUsername != null && !normalizedUsername.isBlank()
                && userRepository.existsByUsername(normalizedUsername)) {
            throw new DuplicateUsernameException(
                    "Ya existe un usuario registrado con el nombre de usuario: " + normalizedUsername
            );
        }

        PasswordHash passwordHash = passwordHasher.hash(command.rawPassword());
        User user = User.register(
                command.username(),
                command.firstName(),
                command.lastName(),
                command.secondLastName(),
                command.email(),
                passwordHash,
                command.role(),
                Instant.now(clock)
        );

        return userRepository.save(user);
    }
}
