package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity;

import com.sebas.globalest.tour.domain.model.CancellationCategory;
import com.sebas.globalest.tour.domain.model.CancellationReason;
import com.sebas.globalest.tour.domain.model.ForceMajeure;
import com.sebas.globalest.tour.domain.model.TourOccurrence;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: la fotografía de una fila de la tabla tour_occurrences.
 *
 * <p>Para qué sirve: le dice a Hibernate cómo se guarda un horario, y sabe convertirse en
 * TourOccurrence y al revés.
 */
@Entity
@Table(name = "tour_occurrences")
public class TourOccurrenceJpaEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tour_id", nullable = false, updatable = false)
    private UUID tourId;

    @Column(name = "occurrence_date", nullable = false)
    private LocalDate date;

    @Column(name = "start_time", nullable = false)
    private LocalTime startTime;

    @Column(name = "end_time", nullable = false)
    private LocalTime endTime;

    @Column(nullable = false)
    private int capacity;

    @Column(name = "time_zone", nullable = false, length = 64)
    private String timeZone;

    // Es null mientras la salida sigue en pie. Los otros tres solo se escriben: nada los lee todavía.
    @Column(name = "cancelled_at")
    private Instant cancelledAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancel_reason", length = 32)
    private CancellationReason cancelReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancel_category", length = 16)
    private CancellationCategory cancelCategory;

    @Column(name = "cancel_note", length = ForceMajeure.MAX_NOTE_LENGTH)
    private String cancelNote;

    protected TourOccurrenceJpaEntity() {
    }

    public TourOccurrenceJpaEntity(
            UUID id,
            UUID tourId,
            LocalDate date,
            LocalTime startTime,
            LocalTime endTime,
            int capacity,
            String timeZone
    ) {
        this.id = id;
        this.tourId = tourId;
        this.date = date;
        this.startTime = startTime;
        this.endTime = endTime;
        this.capacity = capacity;
        this.timeZone = timeZone;
    }

    public static TourOccurrenceJpaEntity fromDomain(TourOccurrence occurrence) {
        return new TourOccurrenceJpaEntity(
                occurrence.id(),
                occurrence.tourId(),
                occurrence.date(),
                occurrence.startTime(),
                occurrence.endTime(),
                occurrence.capacity(),
                occurrence.timeZone().getId()
        );
    }

    public TourOccurrence toDomain() {
        return new TourOccurrence(id, tourId, date, startTime, endTime, capacity, ZoneId.of(timeZone));
    }

    public void cancel(CancellationReason reason, ForceMajeure forceMajeure, Instant now) {
        this.cancelledAt = now;
        this.cancelReason = reason;
        this.cancelCategory = forceMajeure == null ? null : forceMajeure.category();
        this.cancelNote = forceMajeure == null ? null : forceMajeure.note();
    }

    public UUID getId() {
        return id;
    }

    public UUID getTourId() {
        return tourId;
    }

    public LocalDate getDate() {
        return date;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public int getCapacity() {
        return capacity;
    }

    public String getTimeZone() {
        return timeZone;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TourOccurrenceJpaEntity other)) return false;
        return id != null && Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
