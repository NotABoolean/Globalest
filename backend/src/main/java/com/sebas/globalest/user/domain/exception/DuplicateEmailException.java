package com.sebas.globalest.user.domain.exception;

public final class DuplicateEmailException extends DuplicateUserDataException {
    private DuplicateEmailException(String message) {
        super(message);
    }
}
