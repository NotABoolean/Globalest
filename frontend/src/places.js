/**
 * Convierte el nombre de un lugar en un punto del mapa. Usa Nominatim, el buscador gratuito de
 * OpenStreetMap: admite una petición por segundo, así que solo se llama al pulsar "Buscar", nunca
 * mientras se escribe. Lo que se escribe en "Dónde" sale de la aplicación hacia ese servicio.
 */
const SEARCH_URL = 'https://nominatim.openstreetmap.org/search';

const found = new Map(); // lo ya buscado no se vuelve a pedir

/** Devuelve { name, lat, lon, radiusMeters }, o null si el lugar no existe. */
export async function findPlace(text) {
  const key = text.trim().toLowerCase();
  if (found.has(key)) return found.get(key);

  const params = new URLSearchParams({ q: key, format: 'jsonv2', limit: '1', 'accept-language': 'es' });
  const res = await fetch(`${SEARCH_URL}?${params}`);
  if (!res.ok) throw new Error('El buscador de lugares no responde. Prueba dentro de un momento.');
  const [hit] = await res.json();

  let place = null;
  if (hit) {
    const [south, north] = hit.boundingbox.map(Number);
    // De grados a metros: un grado de latitud son unos 111 km. Se busca al menos a 5 km alrededor.
    const radiusMeters = Math.min(100000, Math.max(5000, ((north - south) / 2) * 111000));
    place = { name: hit.name || text.trim(), lat: Number(hit.lat), lon: Number(hit.lon), radiusMeters };
  }
  found.set(key, place);
  return place;
}
