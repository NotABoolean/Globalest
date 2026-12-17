package com.sebas.globalest.user.domain.exception;

public final class DuplicateUsernameException extends DuplicateUserDataException {
    public DuplicateUsernameException(String message) {
        super(message);
    }
}
