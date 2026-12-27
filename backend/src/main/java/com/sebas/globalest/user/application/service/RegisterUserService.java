package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.model.CommonPasswordBlocklist;
import com.sebas.globalest.user.domain.model.PasswordHash;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.RegisterUserCommand;
import com.sebas.globalest.user.domain.port.in.RegisterUserUseCase;
import com.sebas.globalest.user.domain.port.out.AccountMailer;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/**
 * Qué es: el servicio que da de alta a un usuario nuevo, sea viajero o empresa.
 *
 * <p>Para qué sirve: reúne los pasos del registro en un solo sitio, para que el controlador no tenga
 * que conocerlos.
 *
 * <p>Por dentro: convierte la contraseña en un hash, crea el User (que valida sus propias reglas) y lo
 * guarda. No pregunta antes "¿existe ya este correo o esta empresa?": entre la pregunta y el guardado
 * se podría colar otro registro. Es la base de datos la que rechaza el repetido. Con la cuenta ya guardada,
 * avisa a AccountMailer; si el correo falla, la cuenta sigue creada.
 */
@Service
public class RegisterUserService implements RegisterUserUseCase {

    private static final Logger log = LoggerFactory.getLogger(RegisterUserService.class);

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final AccountMailer accountMailer;
    private final Clock clock;

    public RegisterUserService(
            UserRepository userRepository,
            PasswordHasher passwordHasher,
            AccountMailer accountMailer,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.accountMailer = accountMailer;
        this.clock = clock;
    }

    // Sin @Transactional aquí: el chequeo NIST y Argon2id corren fuera de JDBC para no retener
    // conexiones HikariCP. La transacción abre solo en userRepository.save(user).
    // register, se nutre de RegisterUserCommand, UserRepository, PasswordHasher, AccountMailer, Clock y User.register para enviar (User) a -> UserController (vía RegisterUserUseCase)
    @Override
    public User register(RegisterUserCommand command) {
        Objects.requireNonNull(command, "El comando de registro no puede ser nulo.");
        Objects.requireNonNull(command.email(), "El correo electrónico no puede ser nulo.");
        Objects.requireNonNull(command.rawPassword(), "La contraseña no puede ser nula.");

        CommonPasswordBlocklist.ensureNotCompromised(command.rawPassword(), command.username(), command.email());

        // La contraseña real solo existe hasta aquí. A partir de esta línea usamos su hash.
        PasswordHash passwordHash = passwordHasher.hash(command.rawPassword());
        User user = User.register(
                command.username(),
                command.firstName(),
                command.lastName(),
                command.secondLastName(),
                command.email(),
                passwordHash,
                command.role(),
                command.companyName(),
                Instant.now(clock)
        );

        // Si el correo, el usuario o la empresa ya existen, save lanza una excepción "Duplicate...".
        User saved = userRepository.save(user);
        try {
            accountMailer.accountCreated(saved);
        } catch (RuntimeException ex) {
            log.warn("Cuenta {} creada, pero no se pudo enviar su correo.", saved.getId(), ex);
        }
        return saved;
    }
}
