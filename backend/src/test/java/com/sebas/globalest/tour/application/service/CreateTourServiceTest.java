package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.application.event.TourCacheCommitListener;
import com.sebas.globalest.tour.application.event.TourCreatedEvent;
import com.sebas.globalest.tour.domain.exception.TourPromotionNotAllowedException;
import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.port.in.CreateTourCommand;
import com.sebas.globalest.tour.domain.port.out.TourCachePort;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreateTourServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-17T12:00:00Z");
    private static final GeoLocation MADRID = new GeoLocation(new BigDecimal("40.416775"), new BigDecimal("-3.703790"));

    @Mock
    private TourRepository tourRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private TourCachePort tourCachePort;

    private CreateTourService createTourService;

    @BeforeEach
    void setUp() {
        createTourService = new CreateTourService(
                tourRepository,
                eventPublisher,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC)
        );
    }

    @Test
    @DisplayName("COMPANY creando tour promocionado debe guardar y publicar TourCreatedEvent")
    void shouldSaveAndPublishEventForPromotedCompanyTour() {
        UUID authorId = UuidV7.generate();
        var command = new CreateTourCommand(
                authorId,
                AuthorRole.COMPANY,
                "Tour Promocionado",
                "Descripción oficial",
                new BigDecimal("25.00"),
                Duration.ofHours(2),
                MADRID,
                20,
                true
        );
        when(tourRepository.save(any(Tour.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Tour saved = createTourService.create(command);

        assertThat(saved.getAuthorId()).isEqualTo(authorId);
        assertThat(saved.getAuthorRole()).isEqualTo(AuthorRole.COMPANY);
        assertThat(saved.isPromoted()).isTrue();
        assertThat(saved.getCreatedAt()).isEqualTo(FIXED_NOW);
        assertThat(saved.getUpdatedAt()).isEqualTo(FIXED_NOW);

        ArgumentCaptor<TourCreatedEvent> eventCaptor = ArgumentCaptor.forClass(TourCreatedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertThat(eventCaptor.getValue().tour()).isSameAs(saved);
    }

    @Test
    @DisplayName("TRAVELER creando tour no promocionado debe guardar y publicar TourCreatedEvent")
    void shouldSaveAndPublishEventForUnpromotedTravelerTour() {
        UUID authorId = UuidV7.generate();
        var command = new CreateTourCommand(
                authorId,
                AuthorRole.TRAVELER,
                "Ruta Libre",
                "Ruta compartida",
                BigDecimal.ZERO,
                Duration.ofMinutes(90),
                MADRID,
                10,
                false
        );
        when(tourRepository.save(any(Tour.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Tour saved = createTourService.create(command);

        assertThat(saved.getAuthorRole()).isEqualTo(AuthorRole.TRAVELER);
        assertThat(saved.isPromoted()).isFalse();
        verify(tourRepository).save(saved);
        verify(eventPublisher).publishEvent(any(TourCreatedEvent.class));
    }

    @Test
    @DisplayName("TRAVELER intentando promoted=true debe lanzar TourPromotionNotAllowedException sin guardar ni publicar")
    void shouldRejectPromotedTourForTravelerWithoutSavingOrPublishing() {
        var command = new CreateTourCommand(
                UuidV7.generate(),
                AuthorRole.TRAVELER,
                "Tour Prohibido",
                "Descripción",
                BigDecimal.TEN,
                Duration.ofHours(1),
                MADRID,
                5,
                true
        );

        assertThatThrownBy(() -> createTourService.create(command))
                .isInstanceOf(TourPromotionNotAllowedException.class);

        verifyNoInteractions(tourRepository, eventPublisher);
    }

    @Test
    @DisplayName("TourCacheCommitListener debe poblar la caché al recibir TourCreatedEvent")
    void shouldPopulateCacheOnTourCreatedEvent() {
        Tour tour = Tour.create(
                UuidV7.generate(),
                AuthorRole.COMPANY,
                "Tour Cacheado",
                "Descripción",
                BigDecimal.TEN,
                Duration.ofHours(1),
                MADRID,
                10,
                true,
                FIXED_NOW
        );
        var listener = new TourCacheCommitListener(tourCachePort);

        listener.onTourCreated(new TourCreatedEvent(tour));

        verify(tourCachePort).put(tour);
    }
}
