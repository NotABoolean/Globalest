package com.sebas.globalest.user.domain.exception;

public class InvalidRefreshTokenException extends RuntimeException {
    public InvalidRefreshTokenException() {
        super("El refresh token es inválido, ha expirado o fue revocado.");
    }

    public InvalidRefreshTokenException(String message) {
        super(message);
    }
}
