package com.sebas.globalest.booking.domain.port.in;

import java.util.UUID;

/**
 * Qué es: la "hoja de datos" que viaja del controlador al servicio para reservar.
 *
 * <p>Para qué sirve: idempotencyKey es opcional: identifica el intento para poder repetirlo sin
 * reservar dos veces.
 */
public record CreateBookingCommand(UUID occurrenceId, UUID userId, int seats, String idempotencyKey) {}
