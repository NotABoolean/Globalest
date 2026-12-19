package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.user.domain.model.User;
import java.util.UUID;

/**
 * Qué es: la puerta de entrada para consultar un perfil.
 *
 * <p>Para qué sirve: define qué se puede pedir, sin decir cómo se hace.
 *
 * <p>Por dentro: la implementa GetUserProfileService.
 */
public interface GetUserProfileUseCase {
    User getById(UUID userId);
}
