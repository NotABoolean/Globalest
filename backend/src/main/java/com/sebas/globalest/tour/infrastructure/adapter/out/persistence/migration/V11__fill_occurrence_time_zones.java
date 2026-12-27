package com.sebas.globalest.tour.infrastructure.adapter.out.persistence.migration;

import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.port.out.TimeZoneResolver;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Qué es: una migración escrita en Java en vez de en SQL. Flyway la ejecuta una sola vez, después de V10.
 *
 * <p>Para qué sirve: pone la zona horaria a las salidas que ya existían, según el lugar de encuentro de
 * su tour.
 *
 * <p>Por dentro: Flyway saca la versión y la descripción del nombre de la clase, por eso se llama así.
 * Todo va en una transacción: o se rellenan todas o no cambia nada.
 */
@Component
public class V11__fill_occurrence_time_zones extends BaseJavaMigration {

    private final TimeZoneResolver timeZoneResolver;

    public V11__fill_occurrence_time_zones(TimeZoneResolver timeZoneResolver) {
        this.timeZoneResolver = timeZoneResolver;
    }

    @Override
    public void migrate(Context context) throws Exception {
        var connection = context.getConnection();
        try (var select = connection.createStatement();
             var update = connection.prepareStatement(
                     "UPDATE tour_occurrences SET time_zone = ? WHERE tour_id = ?");
             var tours = select.executeQuery("""
                     SELECT t.id, ST_Y(t.location) AS lat, ST_X(t.location) AS lon
                     FROM tours t
                     WHERE EXISTS (SELECT 1 FROM tour_occurrences o WHERE o.tour_id = t.id)
                     """)) {
            while (tours.next()) {
                var location = new GeoLocation(tours.getBigDecimal("lat"), tours.getBigDecimal("lon"));
                update.setString(1, timeZoneResolver.zoneAt(location).getId());
                update.setObject(2, tours.getObject("id", UUID.class));
                update.addBatch();
            }
            update.executeBatch();
        }
        try (var alter = connection.createStatement()) {
            alter.execute("ALTER TABLE tour_occurrences ALTER COLUMN time_zone SET NOT NULL");
        }
    }
}
