package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.ViewerId;
import com.sebas.globalest.tour.domain.port.out.TourHistoryPort;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetTourHistoryServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-17T12:00:00Z");
    private static final GeoLocation MADRID = new GeoLocation(new BigDecimal("40.416775"), new BigDecimal("-3.703790"));

    @Mock
    private TourHistoryPort tourHistoryPort;

    @Mock
    private TourRepository tourRepository;

    @InjectMocks
    private GetTourHistoryService service;

    @Test
    @DisplayName("Historial vacío debe devolver List.of() sin consultar TourRepository")
    void shouldReturnEmptyListWithoutQueryingRepositoryWhenHistoryIsEmpty() {
        var viewer = new ViewerId.GuestViewer(UuidV7.generate());
        when(tourHistoryPort.getRecentTourIds(viewer, 10)).thenReturn(List.of());

        List<Tour> result = service.getRecentHistory(viewer, 10);

        assertThat(result).isEmpty();
        verifyNoInteractions(tourRepository);
    }

    @Test
    @DisplayName("Debe preservar exactamente el orden de recencia [id3, id1, id2] en una sola consulta y filtrar eliminados")
    void shouldPreserveRecencyOrderAndFilterDeletedToursInSingleBatchQuery() {
        var viewer = new ViewerId.AuthenticatedViewer(UuidV7.generate());
        Tour tour1 = tourWithName("Tour 1");
        Tour tour2 = tourWithName("Tour 2");
        Tour tour3 = tourWithName("Tour 3");
        UUID deletedId = UuidV7.generate();

        List<UUID> recencyIds = List.of(tour3.getId(), deletedId, tour1.getId(), tour2.getId());
        when(tourHistoryPort.getRecentTourIds(viewer, 20)).thenReturn(recencyIds);
        when(tourRepository.findAllByIds(recencyIds)).thenReturn(List.of(tour1, tour2, tour3));

        List<Tour> result = service.getRecentHistory(viewer, 20);

        assertThat(result).containsExactly(tour3, tour1, tour2);
        verify(tourRepository).findAllByIds(recencyIds);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -5, 51})
    @DisplayName("Debe rechazar límites fuera del rango 1..50")
    void shouldRejectInvalidHistoryLimits(int invalidLimit) {
        var viewer = new ViewerId.GuestViewer(UuidV7.generate());

        assertThatThrownBy(() -> service.getRecentHistory(viewer, invalidLimit))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(tourHistoryPort, tourRepository);
    }

    @Test
    @DisplayName("Debe rechazar viewer nulo")
    void shouldRejectNullViewer() {
        assertThatThrownBy(() -> service.getRecentHistory(null, 10))
                .isInstanceOf(NullPointerException.class);
        verifyNoInteractions(tourHistoryPort, tourRepository);
    }

    private Tour tourWithName(String name) {
        return Tour.create(
                UuidV7.generate(),
                AuthorRole.COMPANY,
                name,
                "Descripción",
                BigDecimal.TEN,
                Duration.ofHours(1),
                MADRID,
                10,
                false,
                FIXED_NOW
        );
    }
}
