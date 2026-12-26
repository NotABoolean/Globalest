package com.sebas.globalest.user.application.service;

import com.sebas.globalest.media.domain.model.StoredPhoto;
import com.sebas.globalest.media.domain.port.in.PhotoLibraryUseCase;
import com.sebas.globalest.media.domain.port.in.PhotoSource;
import com.sebas.globalest.user.domain.model.User;
import com.sebas.globalest.user.domain.model.UserTestDataBuilder;
import com.sebas.globalest.user.domain.port.out.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfilePhotoServiceTest {

    private static final String OLD = "0193f0a0-0000-7000-8000-000000000001.jpg";
    private static final String NEW = "0193f0a0-0000-7000-8000-000000000002.jpg";

    @Mock
    private UserRepository userRepository;

    @Mock
    private PhotoLibraryUseCase photoLibrary;

    @Mock
    private PhotoSource upload;

    private ProfilePhotoService service;
    private final User user = UserTestDataBuilder.aUser().withPhoto(OLD).build();

    @BeforeEach
    void setUp() {
        var clock = Clock.fixed(Instant.parse("2026-12-26T10:00:00Z"), ZoneOffset.UTC);
        service = new ProfilePhotoService(userRepository, photoLibrary, clock);
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
    }

    @Test
    @DisplayName("Cambiar la foto guarda la nueva y borra la anterior")
    void shouldReplacePhotoAndDeleteThePreviousOne() {
        when(photoLibrary.store(upload)).thenReturn(new StoredPhoto(NEW, "image/jpeg", 10, 5, 5));
        when(userRepository.update(any())).thenAnswer(call -> call.getArgument(0));

        assertThat(service.change(user.getId(), upload).getPhoto()).isEqualTo(NEW);

        verify(photoLibrary).delete(OLD);
        verify(photoLibrary, never()).delete(NEW);
    }

    @Test
    @DisplayName("Quitar la foto borra también el archivo")
    void shouldDeleteTheFileWhenRemoving() {
        when(userRepository.update(any())).thenAnswer(call -> call.getArgument(0));

        assertThat(service.remove(user.getId()).getPhoto()).isNull();

        verify(photoLibrary).delete(OLD);
    }

    @Test
    @DisplayName("Si no se puede guardar el usuario, se borra la foto nueva y se conserva la anterior")
    void shouldKeepThePreviousPhotoWhenSavingFails() {
        when(photoLibrary.store(upload)).thenReturn(new StoredPhoto(NEW, "image/jpeg", 10, 5, 5));
        when(userRepository.update(any())).thenThrow(new IllegalStateException("sin base de datos"));

        assertThatThrownBy(() -> service.change(user.getId(), upload)).isInstanceOf(IllegalStateException.class);

        verify(photoLibrary).delete(NEW);
        verify(photoLibrary, never()).delete(OLD);
    }
}
