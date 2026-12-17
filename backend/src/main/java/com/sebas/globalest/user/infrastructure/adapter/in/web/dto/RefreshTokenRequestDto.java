package com.sebas.globalest.user.infrastructure.adapter.in.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshTokenRequestDto(
        @NotBlank(message = "El refresh token es obligatorio.")
        @Size(max = 512)
        String refreshToken
) {
    @Override
    public String toString() {
        return "RefreshTokenRequestDto[refreshToken=REDACTED]";
    }
}
