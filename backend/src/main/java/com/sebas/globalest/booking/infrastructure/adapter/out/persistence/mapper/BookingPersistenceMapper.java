package com.sebas.globalest.booking.infrastructure.adapter.out.persistence.mapper;

import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.infrastructure.adapter.out.persistence.entity.BookingJpaEntity;

/**
 * Qué es: el traductor entre Booking (dominio) y BookingJpaEntity (tabla).
 *
 * <p>Para qué sirve: mantiene separadas las reglas del negocio y la base de datos. Copia campo a
 * campo.
 */
public final class BookingPersistenceMapper {

    private BookingPersistenceMapper() {
    }

    public static BookingJpaEntity toEntity(Booking booking) {
        if (booking == null) {
            return null;
        }
        return new BookingJpaEntity(
                booking.getId(),
                booking.getTourId(),
                booking.getUserId(),
                booking.getSeats(),
                booking.getTotalPrice(),
                booking.getStatus(),
                booking.getIdempotencyKey(),
                booking.getCreatedAt(),
                booking.getUpdatedAt()
        );
    }

    public static Booking toDomain(BookingJpaEntity entity) {
        if (entity == null) {
            return null;
        }
        return new Booking(
                entity.getId(),
                entity.getTourId(),
                entity.getUserId(),
                entity.getSeats(),
                entity.getTotalPrice(),
                entity.getStatus(),
                entity.getIdempotencyKey(),
                entity.getCreatedAt(),
                entity.getUpdatedAt()
        );
    }
}
