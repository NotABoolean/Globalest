package com.sebas.globalest.tour.infrastructure.adapter.in.web.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;
import java.time.LocalTime;

/**
 * Qué es: el JSON que envía el cliente para añadir un horario.
 *
 * <p>Para qué sirve: exige fecha, horas y plazas antes de seguir.
 */
public record CreateOccurrenceRequestDto(
        @NotNull(message = "La fecha es obligatoria.")
        LocalDate date,

        @NotNull(message = "La hora de inicio es obligatoria.")
        LocalTime startTime,

        @NotNull(message = "La hora de fin es obligatoria.")
        LocalTime endTime,

        @NotNull(message = "La capacidad es obligatoria.")
        @Min(value = 1, message = "La capacidad debe ser mayor que cero.")
        Integer capacity
) {}
