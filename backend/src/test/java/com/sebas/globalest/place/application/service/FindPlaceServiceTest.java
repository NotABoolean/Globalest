package com.sebas.globalest.place.application.service;

import com.sebas.globalest.place.domain.exception.PlaceNotFoundException;
import com.sebas.globalest.place.domain.exception.PlaceSearchUnavailableException;
import com.sebas.globalest.place.domain.model.Place;
import com.sebas.globalest.place.domain.model.PlaceLookup;
import com.sebas.globalest.place.domain.port.out.PlaceCache;
import com.sebas.globalest.place.domain.port.out.PlaceProvider;
import com.sebas.globalest.place.domain.port.out.PlaceSearchTurn;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FindPlaceServiceTest {

    private static final Place MADRID = new Place("Madrid", 40.4168, -3.7038, 20_000);

    @Mock
    private PlaceCache cache;
    @Mock
    private PlaceSearchTurn turn;
    @Mock
    private PlaceProvider provider;

    private FindPlaceService service;

    @BeforeEach
    void setUp() {
        service = new FindPlaceService(cache, turn, provider);
    }

    @Test
    @DisplayName("Lo ya buscado se responde sin gastar turno, aunque cambien mayúsculas y espacios")
    void shouldAnswerFromCache() {
        when(cache.get("nueva york")).thenReturn(Optional.of(new PlaceLookup(Optional.of(MADRID))));

        assertThat(service.find("  NUEVA   York ")).isEqualTo(MADRID);
        verifyNoInteractions(turn, provider);
    }

    @Test
    @DisplayName("Lo nuevo espera turno, se pregunta y se guarda")
    void shouldAskProviderAndRemember() {
        when(cache.get("madrid")).thenReturn(Optional.empty());
        when(turn.await()).thenReturn(true);
        when(provider.lookUp("madrid")).thenReturn(Optional.of(MADRID));

        assertThat(service.find("Madrid")).isEqualTo(MADRID);
        verify(cache).put("madrid", new PlaceLookup(Optional.of(MADRID)));
    }

    @Test
    @DisplayName("Si otro encontró lo mismo mientras esperábamos, no se pregunta otra vez")
    void shouldCheckCacheAgainAfterWaiting() {
        when(cache.get("madrid"))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(new PlaceLookup(Optional.of(MADRID))));
        when(turn.await()).thenReturn(true);

        assertThat(service.find("madrid")).isEqualTo(MADRID);
        verifyNoInteractions(provider);
    }

    @Test
    @DisplayName("Un lugar que no existe también se recuerda")
    void shouldRememberMissingPlaces() {
        when(cache.get("xyz")).thenReturn(Optional.empty());
        when(turn.await()).thenReturn(true);
        when(provider.lookUp("xyz")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.find("xyz")).isInstanceOf(PlaceNotFoundException.class);
        verify(cache).put("xyz", new PlaceLookup(Optional.empty()));
    }

    @Test
    @DisplayName("Con demasiada cola se avisa y no se pregunta")
    void shouldFailWhenQueueIsFull() {
        when(cache.get("madrid")).thenReturn(Optional.empty());
        when(turn.await()).thenReturn(false);

        assertThatThrownBy(() -> service.find("madrid")).isInstanceOf(PlaceSearchUnavailableException.class);
        verifyNoInteractions(provider);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   ", "a\u0001b"})
    @DisplayName("Rechaza textos vacíos o con caracteres de control")
    void shouldRejectInvalidText(String text) {
        assertThatThrownBy(() -> service.find(text)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(cache, turn, provider);
    }

    @Test
    @DisplayName("Normaliza tildes y separa caché e idioma cuando llega Accept-Language")
    void shouldNormalizeAccentsAndPassLanguage() {
        when(cache.get("malaga", "ca")).thenReturn(Optional.empty());
        when(turn.await()).thenReturn(true);
        when(provider.lookUp("malaga", "ca")).thenReturn(Optional.of(MADRID));

        assertThat(service.find("  Málaga ", "ca-ES,ca;q=0.9,en;q=0.8")).isEqualTo(MADRID);
        verify(cache).put("malaga", "ca", new PlaceLookup(Optional.of(MADRID)));
    }

    @Test
    @DisplayName("Rechaza más de 100 caracteres")
    void shouldRejectTooLongText() {
        assertThatThrownBy(() -> service.find("a".repeat(101))).isInstanceOf(IllegalArgumentException.class);
    }
}
