package com.sebas.globalest.user.domain.exception;

/**
 * Qué es: el aviso de "ya hay una empresa con ese nombre".
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 409 con el código DUPLICATE_COMPANY_NAME.
 *
 * <p>Por dentro: la lanza UserPostgresAdapter cuando PostgreSQL rechaza el guardado por la restricción
 * uk_users_company_name.
 */
public final class DuplicateCompanyNameException extends DuplicateUserDataException {
    public DuplicateCompanyNameException(String message) {
        super(message);
    }
}
