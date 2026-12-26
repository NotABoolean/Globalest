package com.sebas.globalest.user.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.user.domain.model.Role;
import com.sebas.globalest.user.domain.model.User;

import java.time.Instant;
import java.util.UUID;

/**
 * Qué es: el JSON que devolvemos con los datos de un usuario.
 *
 * <p>Para qué sirve: elige qué se enseña. El hash de la contraseña no está en la lista, así que no
 * puede escaparse.
 */
public record UserResponseDto(
        UUID id,
        String username,
        String firstName,
        String lastName,
        String secondLastName,
        String email,
        Role role,
        String companyName,
        String photo,
        Instant createdOn
) {
    // from, se nutre de User para enviar (UserResponseDto) a -> UserController
    public static UserResponseDto from(User user) {
        return new UserResponseDto(
                user.getId(),
                user.getUsername(),
                user.getFirstName(),
                user.getLastName(),
                user.getSecondLastName(),
                user.getEmail().value(),
                user.getRole(),
                user.getCompanyName(),
                user.getPhoto(),
                user.getCreatedOn()
        );
    }
}
