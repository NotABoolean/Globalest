package com.sebas.globalest.user.domain.port.in;

import com.sebas.globalest.user.domain.model.AuthTokens;

public interface LoginUseCase {
    AuthTokens login(LoginCommand command);
}
