package com.sebas.globalest.user.domain.port.in;

import java.util.UUID;

/**
 * Qué es: la puerta de entrada para que alguien elimine su cuenta.
 *
 * <p>Por dentro: la implementa DeleteAccountService.
 */
public interface DeleteAccountUseCase {
    /**
     * Elimina la cuenta para siempre. Lanza WrongPasswordException si la contraseña no es la actual.
     */
    void delete(UUID userId, String currentPassword);
}
