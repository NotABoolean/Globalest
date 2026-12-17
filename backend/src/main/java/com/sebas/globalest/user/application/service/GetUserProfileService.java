package com.sebas.globalest.user.application.service;

import com.sebas.globalest.user.domain.exception.UserNotFoundException;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.port.in.GetUserProfileUseCase;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Objects;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class GetUserProfileService implements GetUserProfileUseCase {

    private final UserRepository userRepository;

    public GetUserProfileService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    // getById, se nutre de UUID (userId) y UserRepository para enviar (User) a -> UserController (vía GetUserProfileUseCase)
    @Override
    public User getById(UUID userId) {
        Objects.requireNonNull(userId, "El identificador del usuario es obligatorio.");
        return userRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("Usuario no encontrado."));
    }
}
