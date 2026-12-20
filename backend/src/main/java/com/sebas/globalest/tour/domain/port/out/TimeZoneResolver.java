package com.sebas.globalest.tour.domain.port.out;

import com.sebas.globalest.tour.domain.model.GeoLocation;

import java.time.ZoneId;

/**
 * Qué es: lo que el dominio necesita para saber qué hora es en un punto del mapa.
 *
 * <p>Para qué sirve: "a las 10:00" no significa lo mismo en Kioto que en Madrid. Con la zona horaria se
 * sabe el momento exacto en que empieza una salida.
 *
 * <p>Por dentro: la implementa TimeshapeTimeZoneResolver.
 */
public interface TimeZoneResolver {
    ZoneId zoneAt(GeoLocation location);
}
