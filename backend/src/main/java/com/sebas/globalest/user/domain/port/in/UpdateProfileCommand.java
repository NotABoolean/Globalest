package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.user.domain.model.Email;

import java.util.UUID;

/**
 * Qué es: los datos con los que un usuario cambia su perfil.
 *
 * <p>Para qué sirve: lleva todos los datos editables, también los que no cambian. "currentPassword" solo
 * hace falta si cambia el correo.
 */
public record UpdateProfileCommand(
        UUID userId,
        String username,
        String firstName,
        String lastName,
        String secondLastName,
        Email email,
        String companyName,
        String currentPassword
) {
    @Override
    public String toString() {
        return "UpdateProfileCommand[userId=" + userId + "]";
    }
}
