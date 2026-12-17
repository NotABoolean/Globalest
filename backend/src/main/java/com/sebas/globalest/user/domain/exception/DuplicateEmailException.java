package com.sebas.globalest.user.domain.exception;

public final class DuplicateEmailException extends DuplicateUserDataException {
    public DuplicateEmailException(String message) {
        super(message);
    }
}
