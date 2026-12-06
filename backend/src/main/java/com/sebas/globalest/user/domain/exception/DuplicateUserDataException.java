package com.sebas.globalest.user.domain.exception;

public sealed class DuplicateUserDataException extends RuntimeException
        permits DuplicateEmailException, DuplicateUsernameException {
    protected DuplicateUserDataException(String message) {
        super(message);
    }
}