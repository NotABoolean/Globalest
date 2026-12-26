package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.exception.UserNotFoundException;
import com.sebas.globalest.user.domain.model.CommonPasswordBlocklist;
import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.ChangePasswordUseCase;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;
import com.sebas.globalest.user.domain.port.out.RefreshTokenStore;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: el servicio que cambia la contraseña.
 *
 * <p>Para qué sirve: quien cambia la contraseña suele hacerlo porque sospecha que otro la sabe. Por eso, al
 * terminar, se cierran todas las sesiones de la cuenta.
 *
 * <p>Por dentro: comprueba la actual, aplica a la nueva las mismas reglas que en el registro y guarda su
 * hash. Ojo: un access token ya emitido sigue valiendo hasta que caduca, 15 minutos como mucho.
 */
// Sin @Transactional en clase: Argon2id es lento a propósito y no debe retener una conexión.
@Service
public class ChangePasswordService implements ChangePasswordUseCase {

    private final UserRepository userRepository;
    private final PasswordHasher passwordHasher;
    private final RefreshTokenStore refreshTokenStore;
    private final Clock clock;

    public ChangePasswordService(
            UserRepository userRepository,
            PasswordHasher passwordHasher,
            RefreshTokenStore refreshTokenStore,
            Clock clock
    ) {
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.refreshTokenStore = refreshTokenStore;
        this.clock = clock;
    }

    // change, se nutre de UserRepository, PasswordHasher, CommonPasswordBlocklist, RefreshTokenStore y Clock para enviar (void) a -> UserController (vía ChangePasswordUseCase)
    @Override
    public void change(UUID userId, String currentPassword, Password newPassword) {
        Objects.requireNonNull(newPassword, "La contraseña nueva es obligatoria.");
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("Usuario no encontrado."));

        CurrentPasswordCheck.verify(passwordHasher, user, currentPassword);
        CommonPasswordBlocklist.ensureNotCompromised(newPassword, user.getUsername(), user.getEmail());

        userRepository.update(user.withPassword(passwordHasher.hash(newPassword), Instant.now(clock)));
        // Después de guardar: si se cerraran antes, se podría volver a entrar con la contraseña vieja.
        refreshTokenStore.revokeAll(userId);
    }
}
