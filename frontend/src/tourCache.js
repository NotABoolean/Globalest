/**
 * Memoria de los tours ya descargados con tope LRU (200) y caducidad (5 min). Sirve para abrir la
 * ficha al instante con lo que enseñaba la tarjeta y para resolver los nombres en "Mis reservas".
 */
const MAX_ENTRIES = 200;
const TTL_MS = 5 * 60 * 1000;
const tours = new Map(); // id -> { tour, isPin, expiresAt }

function writeEntry(tour, isPin) {
  if (!tour?.id) return;
  if (tours.has(tour.id)) tours.delete(tour.id);
  tours.set(tour.id, { tour, isPin, expiresAt: Date.now() + TTL_MS });
  if (tours.size > MAX_ENTRIES) {
    tours.delete(tours.keys().next().value);
  }
}

export function rememberTours(list) {
  for (const tour of list) writeEntry(tour, false);
}

/** Los tours del mapa vienen incompletos: no deben pisar una ficha completa que aún esté fresca. */
export function rememberPins(list) {
  const now = Date.now();
  for (const tour of list) {
    const existing = tours.get(tour.id);
    if (existing && !existing.isPin && existing.expiresAt > now) continue;
    writeEntry(tour, true);
  }
}

export function recallTour(id) {
  const entry = tours.get(id);
  if (!entry) return null;
  if (entry.expiresAt <= Date.now()) {
    tours.delete(id);
    return null;
  }
  return entry.tour;
}

/** Solo si está guardada la ficha completa, con todas sus fotos. Los pines del mapa no valen. */
export function recallFullTour(id) {
  const tour = recallTour(id);
  return tour && !tours.get(id).isPin ? tour : null;
}

export function invalidateTour(id) {
  tours.delete(id);
}

export function clearTourCache() {
  tours.clear();
}
