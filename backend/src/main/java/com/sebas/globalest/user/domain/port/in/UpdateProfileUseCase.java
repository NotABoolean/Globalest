package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.user.domain.model.User;

/**
 * Qué es: la puerta de entrada para que un usuario cambie sus datos.
 *
 * <p>Por dentro: la implementa UpdateProfileService.
 */
public interface UpdateProfileUseCase {
    User update(UpdateProfileCommand command);
}
