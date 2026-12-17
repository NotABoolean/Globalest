package com.sebas.globalest.user.domain.port.in;

public interface LogoutUseCase {
    void logout(String rawRefreshToken);
}
