package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.exception.UserNotFoundException;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.UpdateProfileCommand;
import com.sebas.globalest.user.domain.port.in.UpdateProfileUseCase;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/**
 * Qué es: el servicio que cambia los datos de un usuario.
 *
 * <p>Para qué sirve: alimenta la pantalla "Editar mis datos".
 *
 * <p>Por dentro: el correo es la llave de la cuenta, así que cambiarlo exige la contraseña actual. Como en
 * el registro, que un dato esté repetido lo decide la base de datos.
 */
// Sin @Transactional en clase: Argon2id es lento a propósito y no debe retener una conexión.
@Service
public class UpdateProfileService implements UpdateProfileUseCase {

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final Clock clock;

    public UpdateProfileService(UserRepository userRepository, PasswordHasher passwordHasher, Clock clock) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.clock = clock;
    }

    // update, se nutre de UpdateProfileCommand, UserRepository, PasswordHasher y Clock para enviar (User) a -> UserController (vía UpdateProfileUseCase)
    @Override
    public User update(UpdateProfileCommand command) {
        Objects.requireNonNull(command, "El comando de perfil no puede ser nulo.");
        User user = userRepository.findById(command.userId())
                .orElseThrow(() -> new UserNotFoundException("Usuario no encontrado."));

        if (!user.getEmail().equals(command.email())) {
            CurrentPasswordCheck.verify(passwordHasher, user, command.currentPassword());
        }
        return userRepository.update(user.withProfile(
                command.username(),
                command.firstName(),
                command.lastName(),
                command.secondLastName(),
                command.email(),
                command.companyName(),
                Instant.now(clock)
        ));
    }
}
