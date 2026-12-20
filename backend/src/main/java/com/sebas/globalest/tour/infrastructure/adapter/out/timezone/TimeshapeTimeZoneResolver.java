package com.sebas.globalest.tour.infrastructure.adapter.out.timezone;

import com.sebas.globalest.tour.domain.model.GeoLocation;
import com.sebas.globalest.tour.domain.port.out.TimeZoneResolver;
import net.iakovlev.timeshape.TimeZoneEngine;
import org.springframework.stereotype.Component;

import java.lang.ref.SoftReference;
import java.time.ZoneId;
import java.time.ZoneOffset;

/**
 * Qué es: la pieza que averigua la zona horaria de unas coordenadas.
 *
 * <p>Para qué sirve: el autor de un tour no tiene que elegirla, y no se puede equivocar.
 *
 * <p>Por dentro: usa Timeshape, una librería que trae dibujados los límites de todas las zonas del mundo,
 * también en el mar. Ese mapa ocupa unos 200 MB y tarda unos segundos en cargar, así que se carga la
 * primera vez que hace falta. SoftReference permite a Java soltarlo si se queda sin memoria; si luego se
 * necesita, se vuelve a cargar.
 */
@Component
public class TimeshapeTimeZoneResolver implements TimeZoneResolver {

    private SoftReference<TimeZoneEngine> cached = new SoftReference<>(null);

    @Override
    public ZoneId zoneAt(GeoLocation location) {
        return engine()
                .query(location.latitude().doubleValue(), location.longitude().doubleValue())
                .orElse(ZoneOffset.UTC);
    }

    /**
     * "synchronized" hace que dos peticiones a la vez no carguen el mapa dos veces.
     */
    private synchronized TimeZoneEngine engine() {
        TimeZoneEngine engine = cached.get();
        if (engine == null) {
            engine = TimeZoneEngine.initialize();
            cached = new SoftReference<>(engine);
        }
        return engine;
    }
}
