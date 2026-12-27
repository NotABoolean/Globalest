package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.exception.WrongPasswordException;
import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.out.PasswordHasher;

/**
 * Qué es: la comprobación de que quien cambia un dato delicado conoce la contraseña.
 *
 * <p>Para qué sirve: si alguien encuentra tu sesión abierta, no puede quedarse con la cuenta cambiando
 * el correo o la contraseña.
 */
final class CurrentPasswordCheck {

    private CurrentPasswordCheck() {
    }

    static void verify(PasswordHasher passwordHasher, User user, String currentPassword) {
        // Igual que en el login: calcular un hash cuesta, así que un texto enorme se rechaza antes.
        if (currentPassword == null
                || currentPassword.length() > Password.MAX_LENGTH
                || !passwordHasher.matches(currentPassword, user.getPasswordHash())) {
            throw new WrongPasswordException();
        }
    }
}
