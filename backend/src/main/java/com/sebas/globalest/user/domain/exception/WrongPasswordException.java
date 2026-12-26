package com.sebas.globalest.user.domain.exception;

/**
 * Qué es: el aviso de "la contraseña actual no es esa" al cambiar un dato delicado.
 *
 * <p>Para qué sirve: el cliente lo recibe como un error 422. No es un 401, porque la sesión sí es válida:
 * con un 401 la aplicación intentaría renovarla y repetiría la petición.
 */
public class WrongPasswordException extends RuntimeException {
    public WrongPasswordException() {
        super("La contraseña actual no es correcta.");
    }
}
