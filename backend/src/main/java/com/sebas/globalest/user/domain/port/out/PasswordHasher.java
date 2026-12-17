package com.sebas.globalest.user.domain.port.out;

import com.sebas.globalest.user.domain.model.Password;
import com.sebas.globalest.user.domain.model.PasswordHash;

public interface PasswordHasher {
    PasswordHash hash(Password rawPassword);
    boolean matches(Password rawPassword, PasswordHash hash);
    boolean matchesRaw(String rawPassword, PasswordHash hash);
}
