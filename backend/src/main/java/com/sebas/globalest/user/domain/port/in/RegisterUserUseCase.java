package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.user.domain.model.User;

public interface RegisterUserUseCase {
    User register(RegisterUserCommand command);
}
