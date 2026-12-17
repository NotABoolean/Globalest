package com.sebas.globalest.booking.infrastructure.adapter.in.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateBookingRequestDto(
        @NotNull(message = "El identificador del tour es obligatorio.")
        UUID tourId,

        @NotNull(message = "El número de plazas es obligatorio.")
        @Min(value = 1, message = "Debes reservar al menos 1 plaza.")
        Integer seats
) {}
