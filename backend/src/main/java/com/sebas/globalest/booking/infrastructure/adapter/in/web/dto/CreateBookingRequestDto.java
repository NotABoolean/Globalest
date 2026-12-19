package com.sebas.globalest.booking.infrastructure.adapter.in.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Qué es: el JSON que envía el cliente para reservar.
 *
 * <p>Para qué sirve: no incluye precio ni usuario a propósito: los pone el servidor para que nadie los
 * manipule.
 */
public record CreateBookingRequestDto(
        @NotNull(message = "El identificador del tour es obligatorio.")
        UUID tourId,

        @NotNull(message = "El número de plazas es obligatorio.")
        @Min(value = 1, message = "Debes reservar al menos 1 plaza.")
        Integer seats
) {}
