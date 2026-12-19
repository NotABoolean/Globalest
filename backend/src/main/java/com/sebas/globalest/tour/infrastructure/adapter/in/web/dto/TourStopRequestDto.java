package com.sebas.globalest.tour.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.model.TourStop;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Qué es: una parada dentro del JSON que envía el cliente para publicar un tour.
 *
 * <p>Para qué sirve: hace un primer filtro con mensajes claros por campo. No lleva número de orden:
 * manda el orden en que llegan en la lista.
 */
public record TourStopRequestDto(
        @NotBlank(message = "El nombre de la parada es obligatorio.")
        @Size(max = 150, message = "El nombre de la parada no puede superar los 150 caracteres.")
        String name,

        @Size(max = 1000, message = "La descripción de la parada no puede superar los 1000 caracteres.")
        String description,

        @NotNull(message = "La latitud de la parada es obligatoria.")
        @DecimalMin(value = "-90.0", message = "La latitud mínima es -90.")
        @DecimalMax(value = "90.0", message = "La latitud máxima es 90.")
        BigDecimal latitude,

        @NotNull(message = "La longitud de la parada es obligatoria.")
        @DecimalMin(value = "-180.0", message = "La longitud mínima es -180.")
        @DecimalMax(value = "180.0", message = "La longitud máxima es 180.")
        BigDecimal longitude
) {
    public TourStop toDomain() {
        return new TourStop(name, description, new GeoLocation(latitude, longitude));
    }
}
