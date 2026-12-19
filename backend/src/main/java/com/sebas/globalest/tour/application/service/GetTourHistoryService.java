package com.sebas.globalest.tour.application.service;

import com.sebas.globalest.tour.domain.model.Tour;
import com.sebas.globalest.tour.domain.model.ViewerId;
import com.sebas.globalest.tour.domain.port.in.GetTourHistoryUseCase;
import com.sebas.globalest.tour.domain.port.out.TourHistoryPort;
import com.sebas.globalest.tour.domain.port.out.TourRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Qué es: el servicio de "vistos recientemente".
 *
 * <p>Para qué sirve: devuelve los últimos tours que ha abierto una persona, con o sin cuenta.
 *
 * <p>Por dentro: Redis guarda el orden (solo ids) y PostgreSQL los datos de cada tour.
 */
@Service
@Transactional(readOnly = true)
public class GetTourHistoryService implements GetTourHistoryUseCase {

    public static final int MAX_LIMIT = 50;

    private final TourHistoryPort tourHistoryPort;
    private final TourRepository tourRepository;

    public GetTourHistoryService(TourHistoryPort tourHistoryPort, TourRepository tourRepository) {
        this.tourHistoryPort = tourHistoryPort;
        this.tourRepository = tourRepository;
    }

    // getRecentHistory, se nutre de ViewerId, TourHistoryPort y TourRepository para enviar (List<Tour>) a -> TourController (vía GetTourHistoryUseCase)
    @Override
    public List<Tour> getRecentHistory(ViewerId viewer, int limit) {
        Objects.requireNonNull(viewer, "El identificador del visitante es obligatorio.");
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new IllegalArgumentException("El límite del historial debe estar entre 1 y 50.");
        }

        List<UUID> recentIds = tourHistoryPort.getRecentTourIds(viewer, limit);
        if (recentIds.isEmpty()) {
            return List.of();
        }

        Map<UUID, Tour> toursById = tourRepository.findAllByIds(recentIds).stream()
                .collect(Collectors.toMap(Tour::getId, Function.identity()));

        // PostgreSQL devuelve los tours en cualquier orden, así que recorremos los ids de Redis para
        // recuperar el orden de visita. Los tours que ya no existen se saltan.
        return recentIds.stream()
                .map(toursById::get)
                .filter(Objects::nonNull)
                .toList();
    }
}
