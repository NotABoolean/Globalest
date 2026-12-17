package com.sebas.globalest.booking.infrastructure.adapter.out.persistence.mapper;

import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.model.BookingStatus;
import com.sebas.globalest.booking.infrastructure.adapter.out.persistence.entity.BookingJpaEntity;
import com.sebas.globalest.shared.domain.UuidV7;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class BookingPersistenceMapperTest {

    @Test
    @DisplayName("Ida y vuelta (Booking -> BookingJpaEntity -> Booking) debe conservar todos los campos con idempotencyKey")
    void shouldPreserveAllFieldsOnRoundTripWithIdempotencyKey() {
        UUID id = UuidV7.generate();
        UUID tourId = UuidV7.generate();
        UUID userId = UuidV7.generate();
        Instant createdAt = Instant.parse("2026-12-17T14:00:00Z");
        Instant updatedAt = Instant.parse("2026-12-17T14:10:00Z");
        var original = new Booking(
                id,
                tourId,
                userId,
                3,
                new BigDecimal("45.00"),
                BookingStatus.CONFIRMED,
                "idem-key-123",
                createdAt,
                updatedAt
        );

        BookingJpaEntity entity = BookingPersistenceMapper.toEntity(original);
        Booking mapped = BookingPersistenceMapper.toDomain(entity);

        assertThat(entity).isNotNull();
        assertThat(entity.getVersion()).isNull();
        assertThat(mapped).isNotNull();
        assertThat(mapped.getId()).isEqualTo(original.getId());
        assertThat(mapped.getTourId()).isEqualTo(original.getTourId());
        assertThat(mapped.getUserId()).isEqualTo(original.getUserId());
        assertThat(mapped.getSeats()).isEqualTo(3);
        assertThat(mapped.getTotalPrice()).isEqualByComparingTo("45.00");
        assertThat(mapped.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(mapped.getIdempotencyKey()).isEqualTo("idem-key-123");
        assertThat(mapped.getCreatedAt()).isEqualTo(createdAt);
        assertThat(mapped.getUpdatedAt()).isEqualTo(updatedAt);
    }

    @Test
    @DisplayName("Ida y vuelta debe conservar idempotencyKey nulo")
    void shouldPreserveNullIdempotencyKey() {
        Instant now = Instant.parse("2026-12-17T14:00:00Z");
        var original = new Booking(
                UuidV7.generate(),
                UuidV7.generate(),
                UuidV7.generate(),
                1,
                BigDecimal.TEN,
                BookingStatus.CANCELLED,
                null,
                now,
                now
        );

        Booking mapped = BookingPersistenceMapper.toDomain(BookingPersistenceMapper.toEntity(original));

        assertThat(mapped.getIdempotencyKey()).isNull();
        assertThat(mapped.getStatus()).isEqualTo(BookingStatus.CANCELLED);
    }

    @Test
    @DisplayName("Debe devolver null de forma segura cuando la entrada sea null")
    void shouldReturnNullWhenInputIsNull() {
        assertThat(BookingPersistenceMapper.toEntity(null)).isNull();
        assertThat(BookingPersistenceMapper.toDomain(null)).isNull();
    }
}
