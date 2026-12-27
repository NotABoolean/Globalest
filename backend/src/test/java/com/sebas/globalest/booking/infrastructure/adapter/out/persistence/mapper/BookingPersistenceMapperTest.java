package com.sebas.globalest.booking.infrastructure.adapter.out.persistence.mapper;

import com.sebas.globalest.booking.BookingTestData;
import com.sebas.globalest.booking.domain.model.Booking;
import com.sebas.globalest.booking.domain.model.BookingStatus;
import com.sebas.globalest.booking.domain.model.Cancellation;
import com.sebas.globalest.booking.infrastructure.adapter.out.persistence.entity.BookingJpaEntity;
import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.model.CancellationCategory;
import com.sebas.globalest.tour.domain.model.CancellationReason;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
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
        var departure = BookingTestData.departure(ZoneId.of("Europe/Madrid"));
        var original = new Booking(
                id,
                tourId,
                departure,
                userId,
                3,
                new BigDecimal("45.00"),
                BookingStatus.CONFIRMED,
                "idem-key-123",
                createdAt,
                updatedAt,
                null
        );

        BookingJpaEntity entity = BookingPersistenceMapper.toEntity(original);
        Booking mapped = BookingPersistenceMapper.toDomain(entity, departure);

        assertThat(entity.getOccurrenceId()).isEqualTo(departure.occurrenceId());
        assertThat(mapped.getDeparture()).isEqualTo(departure);

        assertThat(entity).isNotNull();
        assertThat(entity.getVersion()).isNull();
        assertThat(mapped).isNotNull();
        assertThat(mapped.getId()).isEqualTo(original.getId());
        assertThat(mapped.getTourId()).isEqualTo(original.getTourId());
        assertThat(mapped.getUserId()).isEqualTo(original.getUserId());
        assertThat(mapped.getSeats()).isEqualTo(3);
        assertThat(mapped.getTotalPrice()).isEqualByComparingTo("45.00");
        assertThat(mapped.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(mapped.getCancellation()).isNull();
        assertThat(mapped.getIdempotencyKey()).isEqualTo("idem-key-123");
        assertThat(mapped.getCreatedAt()).isEqualTo(createdAt);
        assertThat(mapped.getUpdatedAt()).isEqualTo(updatedAt);
    }

    @Test
    @DisplayName("Ida y vuelta debe conservar idempotencyKey nulo y los datos de la cancelación")
    void shouldPreserveNullIdempotencyKey() {
        Instant now = Instant.parse("2026-12-17T14:00:00Z");
        var cancellation = new Cancellation(now, CancellationReason.TOUR_WITHDRAWN, CancellationCategory.SAFETY);
        var original = new Booking(
                UuidV7.generate(),
                UuidV7.generate(),
                null,
                UuidV7.generate(),
                1,
                BigDecimal.TEN,
                BookingStatus.CANCELLED,
                null,
                now,
                now,
                cancellation
        );

        Booking mapped = BookingPersistenceMapper.toDomain(BookingPersistenceMapper.toEntity(original), null);

        assertThat(mapped.getDeparture()).isNull();

        assertThat(mapped.getIdempotencyKey()).isNull();
        assertThat(mapped.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(mapped.getCancellation()).isEqualTo(cancellation);
    }

    @Test
    @DisplayName("Debe devolver null de forma segura cuando la entrada sea null")
    void shouldReturnNullWhenInputIsNull() {
        assertThat(BookingPersistenceMapper.toEntity(null)).isNull();
        assertThat(BookingPersistenceMapper.toDomain(null, null)).isNull();
    }
}
