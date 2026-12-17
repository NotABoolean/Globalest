package com.sebas.globalest.user.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.user.domain.model.Role;
import com.sebas.globalest.user.domain.model.User;

import java.time.Instant;
import java.util.UUID;

public record UserResponseDto(
        UUID id,
        String username,
        String firstName,
        String lastName,
        String secondLastName,
        String email,
        Role role,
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
                user.getCreatedOn()
        );
    }
}
