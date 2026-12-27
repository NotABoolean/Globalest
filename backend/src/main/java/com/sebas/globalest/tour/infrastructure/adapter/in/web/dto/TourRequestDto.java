package com.sebas.globalest.tour.infrastructure.adapter.in.web.dto;

import com.sebas.globalest.tour.domain.model.AuthorRole;
import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.port.in.CreateTourCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * Qué es: el JSON que envía el cliente para publicar un tour.
 *
 * <p>Para qué sirve: las anotaciones hacen un primer filtro con mensajes claros por campo. Las reglas
 * de verdad están en Tour.
 */
public record TourRequestDto(
        @NotBlank(message = "El nombre del tour es obligatorio.")
        @Size(max = 150, message = "El nombre no puede superar los 150 caracteres.")
        String name,

        @NotBlank(message = "La descripción del tour es obligatoria.")
        @Size(max = 2000, message = "La descripción no puede superar los 2000 caracteres.")
        String description,

        @NotNull(message = "El precio es obligatorio.")
        @DecimalMin(value = "0.0", message = "El precio no puede ser negativo.")
        @DecimalMax(value = "100000.0", message = "El precio no puede superar los 100.000.")
        BigDecimal price,

        @NotNull(message = "La duración en minutos es obligatoria.")
        @Min(value = 1, message = "La duración debe ser de al menos 1 minuto.")
        @Max(value = 43200, message = "La duración no puede superar los 30 días (43.200 minutos).")
        Long durationMinutes,

        @NotNull(message = "La latitud es obligatoria.")
        @DecimalMin(value = "-90.0", message = "La latitud mínima es -90.")
        @DecimalMax(value = "90.0", message = "La latitud máxima es 90.")
        BigDecimal latitude,

        @NotNull(message = "La longitud es obligatoria.")
        @DecimalMin(value = "-180.0", message = "La longitud mínima es -180.")
        @DecimalMax(value = "180.0", message = "La longitud máxima es 180.")
        BigDecimal longitude,

        @NotNull(message = "La capacidad es obligatoria.")
        @Min(value = 1, message = "La capacidad debe ser mayor que cero.")
        @Max(value = 10000, message = "La capacidad no puede superar las 10.000 plazas.")
        Integer capacity,

        boolean promoted,

        @Size(max = 5, message = "Un tour no puede tener más de 5 categorías.")
        List<String> categories,

        @Size(max = 10, message = "Un tour no puede tener más de 10 imágenes.")
        List<String> imageUrls,

        // Opcional. @Valid hace que se revisen también los campos de cada parada.
        @Size(max = 20, message = "Un tour no puede tener más de 20 paradas.")
        List<@NotNull(message = "La parada no puede ser nula.") @Valid TourStopRequestDto> stops
) {
    // toCommand, se nutre de TourRequestDto, Duration y GeoLocation para enviar (CreateTourCommand) a -> TourController
    public CreateTourCommand toCommand(UUID authorId, AuthorRole authorRole) {
        return new CreateTourCommand(
                authorId,
                authorRole,
                name,
                description,
                price,
                Duration.ofMinutes(durationMinutes),
                new GeoLocation(latitude, longitude),
                capacity,
                promoted,
                categories == null ? List.of() : categories,
                imageUrls == null ? List.of() : imageUrls,
                stops == null ? List.of() : stops.stream().map(TourStopRequestDto::toDomain).toList()
        );
    }
}
