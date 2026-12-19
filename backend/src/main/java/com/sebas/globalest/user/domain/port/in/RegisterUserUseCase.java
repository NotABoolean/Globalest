package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.user.domain.model.User;

/**
 * Qué es: la puerta de entrada para registrar usuarios.
 *
 * <p>Para qué sirve: el controlador depende de esta interfaz y no de la clase que hace el trabajo, así
 * que se puede cambiar o simular en pruebas.
 *
 * <p>Por dentro: la implementa RegisterUserService.
 */
public interface RegisterUserUseCase {
    User register(RegisterUserCommand command);
}
