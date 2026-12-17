package com.sebas.globalest.user.application.service;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.user.domain.exception.UserNotFoundException;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.model.UserTestDataBuilder;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetUserProfileServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private GetUserProfileService getUserProfileService;

    @Test
    @DisplayName("Debe devolver el usuario cuando existe por id")
    void shouldReturnUserWhenFound() {
        User user = UserTestDataBuilder.aUser().build();
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));

        User result = getUserProfileService.getById(user.getId());

        assertThat(result).isSameAs(user);
    }

    @Test
    @DisplayName("Debe lanzar UserNotFoundException cuando el usuario no existe")
    void shouldThrowUserNotFoundExceptionWhenMissing() {
        UUID missingId = UuidV7.generate();
        when(userRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> getUserProfileService.getById(missingId))
                .isInstanceOf(UserNotFoundException.class);
    }
}
