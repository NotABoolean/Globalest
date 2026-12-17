package com.sebas.globalest.user.domain.port.out;

import com.sebas.globalest.user.domain.model.Email;
import com.sebas.globalest.user.domain.model.User;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository {
    boolean existsByEmail(Email email);
    boolean existsByUsername(String username);
    Optional<User> findByEmail(Email email);
    Optional<User> findById(UUID id);
    User save(User user);
}
