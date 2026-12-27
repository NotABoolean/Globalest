package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.entity;

import com.sebas.globalest.shared.domain.UuidV7;
import com.sebas.globalest.tour.domain.model.TourStop;
import com.sebas.globalest.tour.infrastructure.adapter.out.persistence.mapper.TourPersistenceMapper;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.locationtech.jts.geom.Point;

import java.util.Objects;
import java.util.UUID;

/**
 * Qué es: la fotografía de una fila de la tabla tour_stops.
 *
 * <p>Para qué sirve: le dice a Hibernate cómo se guarda una parada, y sabe convertirse en TourStop y
 * al revés.
 */
@Entity
@Table(name = "tour_stops")
public class TourStopJpaEntity {

    @Id
    @Column(nullable = false, updatable = false)
    private UUID id;

    @Column(name = "tour_id", nullable = false, updatable = false)
    private UUID tourId;

    // Número de orden dentro del tour: del 1 al 20.
    @Column(nullable = false)
    private int position;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 1000)
    private String description;

    @Column(columnDefinition = "geometry(Point,4326)", nullable = false)
    private Point location;

    protected TourStopJpaEntity() {
    }

    public static TourStopJpaEntity fromDomain(UUID tourId, int position, TourStop stop) {
        var entity = new TourStopJpaEntity();
        entity.id = UuidV7.generate();
        entity.tourId = tourId;
        entity.position = position;
        entity.name = stop.name();
        entity.description = stop.description();
        entity.location = TourPersistenceMapper.toPoint(stop.location());
        return entity;
    }

    public TourStop toDomain() {
        return new TourStop(name, description, TourPersistenceMapper.toDomain(location));
    }

    public UUID getId() {
        return id;
    }

    public UUID getTourId() {
        return tourId;
    }

    public int getPosition() {
        return position;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof TourStopJpaEntity other)) return false;
        return id != null && Objects.equals(id, other.id);
    }

    @Override
    public int hashCode() {
        return getClass().hashCode();
    }
}
