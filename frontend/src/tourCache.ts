import type { Tour, TourPin } from './api';

/**
 * Memoria de los tours ya descargados con tope LRU (200) y caducidad (5 min). Sirve para abrir la
 * ficha al instante con lo que enseñaba la tarjeta y para resolver los nombres en "Mis reservas".
 */
export type CachedTour = TourPin & Partial<Tour>;
type CacheEntry =
  | { tour: Tour; isPin: false; expiresAt: number }
  | { tour: TourPin; isPin: true; expiresAt: number };

const MAX_ENTRIES = 200;
const TTL_MS = 5 * 60 * 1000;
const tours = new Map<string, CacheEntry>();

function writeEntry(entry: { tour: Tour; isPin: false } | { tour: TourPin; isPin: true }): void {
  const { id } = entry.tour;
  if (!id) return;
  if (tours.has(id)) tours.delete(id);
  tours.set(id, { ...entry, expiresAt: Date.now() + TTL_MS });
  if (tours.size > MAX_ENTRIES) {
    const oldest = tours.keys().next().value;
    if (oldest !== undefined) tours.delete(oldest);
  }
}

export function rememberTours(list: readonly Tour[]): void {
  for (const tour of list) writeEntry({ tour, isPin: false });
}

/** Los tours del mapa vienen incompletos: no deben pisar una ficha completa que aún esté fresca. */
export function rememberPins(list: readonly TourPin[]): void {
  const now = Date.now();
  for (const tour of list) {
    if (!tour?.id) continue;
    const existing = tours.get(tour.id);
    if (existing && !existing.isPin && existing.expiresAt > now) continue;
    writeEntry({ tour, isPin: true });
  }
}

export function recallTour(id: string): CachedTour | null {
  const entry = tours.get(id);
  if (!entry) return null;
  if (entry.expiresAt <= Date.now()) {
    tours.delete(id);
    return null;
  }
  return entry.tour;
}

/** Solo si está guardada la ficha completa, con todas sus fotos. Los pines del mapa no valen. */
export function recallFullTour(id: string): Tour | null {
  const entry = tours.get(id);
  if (!entry) return null;
  if (entry.expiresAt <= Date.now()) {
    tours.delete(id);
    return null;
  }
  return entry.isPin ? null : entry.tour;
}

export function invalidateTour(id: string): void {
  tours.delete(id);
}

// Explorar no se cierra al cambiar de pantalla y conserva los tours del mapa. Cuando se publica o se
// elimina uno hay que avisarle, o seguiría enseñando los de antes.
const listeners = new Set<() => void>();

export function onToursChange(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function toursChanged(): void {
  for (const listener of listeners) listener();
}

export function clearTourCache(): void {
  tours.clear();
}
