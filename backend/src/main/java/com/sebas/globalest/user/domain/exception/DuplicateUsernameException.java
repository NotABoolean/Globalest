package com.sebas.globalest.user.domain.exception;

public final class DuplicateUsernameException extends DuplicateUserDataException {
    private DuplicateUsernameException(String message) {
        super(message);
    }
}
