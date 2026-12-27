package com.sebas.globalest.tour.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.tour.domain.model.TourStop;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Qué es: el JSON que devolvemos con una parada del tour.
 *
 * <p>Para qué sirve: añade el número de orden (del 1 al 20) para que el cliente pueda pintarlo.
 */
public record TourStopResponseDto(
        int position,
        String name,
        String description,
        BigDecimal latitude,
        BigDecimal longitude
) {
    /** Numera las paradas según su lugar en la lista. Las listas de Java empiezan en 0, por eso el + 1. */
    public static List<TourStopResponseDto> fromAll(List<TourStop> stops) {
        return IntStream.range(0, stops.size())
                .mapToObj(i -> new TourStopResponseDto(
                        i + 1,
                        stops.get(i).name(),
                        stops.get(i).description(),
                        stops.get(i).location().latitude(),
                        stops.get(i).location().longitude()
                ))
                .toList();
    }
}
