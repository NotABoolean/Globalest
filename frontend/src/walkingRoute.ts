import { useEffect, useState } from 'react';
import { formatDistance, formatMinutes } from './format';
import { tr } from './i18n';

export type LatLon = [number, number];
export type RouteLeg = { path: LatLon[]; distance: number; duration: number };
export type RouteSummary = { distance: number; duration: number };

type OsrmResponse = {
  code: string;
  waypoints: { distance: number }[];
  routes: {
    legs: {
      distance: number;
      duration: number;
      steps: { geometry: { coordinates: [number, number][] } }[];
    }[];
  }[];
};

/**
 * Calcula el camino a pie entre varios puntos, siguiendo calles y senderos reales.
 *
 * Usa un servidor público y gratuito (OSRM, de FOSSGIS). Vale para desarrollar, pero no para
 * producción: admite como mucho una petición por segundo y no garantiza estar siempre disponible.
 * Al usarlo, las coordenadas de las paradas salen de tu aplicación hacia ese servidor.
 */
const ROUTING_URL = 'https://routing.openstreetmap.de/routed-foot/route/v1/foot/';

// Si la calle más cercana a una parada está a más de 1 km, el camino no sería creíble.
const MAX_SNAP_METERS = 1000;

/**
 * Recibe puntos [latitud, longitud] y devuelve un tramo por cada pareja de paradas seguidas:
 * { path, distance (metros), duration (segundos) }. Lanza un error si no encuentra camino.
 */
export async function fetchWalkingRoute(points: readonly LatLon[], signal?: AbortSignal): Promise<RouteLeg[]> {
  // El servicio espera primero la longitud, al revés que el mapa.
  const coords = points.map(([lat, lon]) => `${lon},${lat}`).join(';');
  const res = await fetch(`${ROUTING_URL}${coords}?overview=false&steps=true&geometries=geojson`, {
    signal,
  });
  if (!res.ok) {
    throw new Error(tr('El servicio de rutas no está disponible.'));
  }
  const data = (await res.json()) as OsrmResponse;
  if (data.code !== 'Ok' || data.waypoints.some((w) => w.distance > MAX_SNAP_METERS)) {
    throw new Error(tr('No hay un camino a pie entre estas paradas.'));
  }
  return data.routes[0].legs.map((leg) => ({
    path: leg.steps.flatMap((step) => step.geometry.coordinates.map(([lon, lat]): LatLon => [lat, lon])),
    distance: leg.distance,
    duration: leg.duration,
  }));
}

/** Escribe un tramo de forma legible, por ejemplo "1,8 km · 24 min". */
export function formatLeg({ distance, duration }: RouteSummary): string {
  return `${formatDistance(distance)} · ${formatMinutes(duration / 60)}`;
}

/** Suma todos los tramos. */
export function totalLeg(legs: readonly RouteSummary[]): RouteSummary {
  return legs.reduce(
    (sum, leg) => ({ distance: sum.distance + leg.distance, duration: sum.duration + leg.duration }),
    { distance: 0, duration: 0 },
  );
}

/**
 * Mantiene la ruta al día con las paradas. Devuelve { legs, error, loading }.
 *
 * Espera "delay" milisegundos desde el último cambio antes de preguntar, porque al arrastrar una
 * parada hay muchos cambios seguidos y el servidor solo admite una petición por segundo.
 */
export function useWalkingRoute(
  stops: readonly { latitude: number | string; longitude: number | string }[],
  delay = 0,
): { legs: RouteLeg[] | null; error: string | null; loading: boolean } {
  const [answer, setAnswer] = useState<{ key: string; legs?: RouteLeg[]; error?: string } | null>(null);
  // Solo cambia si se mueven los puntos: escribir el nombre de una parada no recalcula la ruta.
  const key = stops.map((s) => `${s.latitude},${s.longitude}`).join(';');

  useEffect(() => {
    const points = key.split(';').map((pair): LatLon => {
      const [lat, lon] = pair.split(',').map(Number);
      return [lat, lon];
    });
    if (points.length < 2) return undefined;
    const controller = new AbortController();
    // Si OSRM falla o no halla camino, devolvemos "error" sin lanzar: la UI sigue pintando líneas
    // rectas entre paradas para que el usuario no se quede bloqueado.
    const timer = setTimeout(() => {
      fetchWalkingRoute(points, controller.signal)
        .then((legs) => setAnswer({ key, legs }))
        .catch((err: unknown) => {
          if (!controller.signal.aborted) {
            setAnswer({ key, error: err instanceof Error ? err.message : String(err) });
          }
        });
    }, delay);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [key, delay]);

  // La respuesta de una ruta anterior no sirve para los puntos de ahora.
  const current = answer?.key === key ? answer : null;
  return {
    legs: current?.legs ?? null,
    error: current?.error ?? null,
    loading: stops.length > 1 && !current,
  };
}
