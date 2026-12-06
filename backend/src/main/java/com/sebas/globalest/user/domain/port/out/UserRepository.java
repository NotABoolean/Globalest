package com.sebas.globalest.user.domain.port.out;

import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.User;

public interface UserRepository {
    boolean existsByEmail(Email email);
    boolean existsByUsername(String username);
    User save(User user);
}
