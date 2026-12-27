package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.Role;

/**
 * Qué es: la "hoja de datos" que viaja del controlador al servicio de registro.
 *
 * <p>Para qué sirve: agrupa todo lo necesario para crear un usuario. companyName llega tal como se
 * escribió; lo limpia User.
 */
public record RegisterUserCommand(
        String username,
        String firstName,
        String lastName,
        String secondLastName,
        Email email,
        Password rawPassword,
        Role role,
        String companyName
) {}
