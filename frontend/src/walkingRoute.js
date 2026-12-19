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
export async function fetchWalkingRoute(points, signal) {
  // El servicio espera primero la longitud, al revés que Leaflet.
  const coords = points.map(([lat, lon]) => `${lon},${lat}`).join(';');
  const res = await fetch(`${ROUTING_URL}${coords}?overview=false&steps=true&geometries=geojson`, {
    signal,
  });
  if (!res.ok) {
    throw new Error('El servicio de rutas no está disponible.');
  }
  const data = await res.json();
  if (data.code !== 'Ok' || data.waypoints.some((w) => w.distance > MAX_SNAP_METERS)) {
    throw new Error('No hay un camino a pie entre estas paradas.');
  }
  return data.routes[0].legs.map((leg) => ({
    path: leg.steps.flatMap((step) => step.geometry.coordinates.map(([lon, lat]) => [lat, lon])),
    distance: leg.distance,
    duration: leg.duration,
  }));
}

/** Escribe un tramo de forma legible, por ejemplo "1,8 km · 24 min". */
export function formatLeg({ distance, duration }) {
  const length =
    distance < 1000
      ? `${Math.round(distance)} m`
      : `${(distance / 1000).toFixed(1).replace('.', ',')} km`;
  const minutes = Math.max(1, Math.round(duration / 60));
  const hours = Math.floor(minutes / 60);
  const time = [hours && `${hours} h`, minutes % 60 && `${minutes % 60} min`].filter(Boolean).join(' ');
  return `${length} · ${time}`;
}
