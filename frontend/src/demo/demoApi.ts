import type {
  ApiError,
  AuthTokens,
  BookedDeparture,
  Booking,
  CreateBookingInput,
  CreateOccurrenceInput,
  CreateReviewInput,
  CreateTourInput,
  FieldViolation,
  ForceMajeureInput,
  Place,
  RegisterUserInput,
  Review,
  Tour,
  TourMapQuery,
  TourMapResponse,
  TourOccurrence,
  TourReviewsSummary,
  UpdateProfileInput,
  UploadedMedia,
  User,
} from '../api';
import { trError } from '../i18n';
import type { BoundingBox } from '../map/box';
import { canStillCancel, needsForceMajeure } from '../tour/departures';
import {
  buildOccurrence,
  createInitialDemoState,
  DEMO_PLACEHOLDER_PHOTO,
  DEMO_PLACES,
  DEMO_USER,
  type DemoState,
  zonedInstant,
} from './demoData';

// v3: hasta la v2, las horas de las salidas se guardaban sin tener en cuenta dónde es el tour.
const STORAGE_KEY = 'globalest_demo_v3';
const DAY_MS = 24 * 60 * 60 * 1000;

let state: DemoState | null = null;

function canUseStorage(): boolean {
  try {
    return typeof globalThis !== 'undefined' && typeof globalThis.localStorage !== 'undefined';
  } catch {
    return false;
  }
}

function loadState(): DemoState {
  if (state) return state;
  if (canUseStorage()) {
    try {
      const raw = globalThis.localStorage.getItem(STORAGE_KEY);
      if (raw) {
        const parsed: unknown = JSON.parse(raw);
        if (
          parsed &&
          typeof parsed === 'object' &&
          'tours' in parsed &&
          Array.isArray(parsed.tours) &&
          'occurrencesByTour' in parsed &&
          parsed.occurrencesByTour &&
          'reviewsByTour' in parsed &&
          parsed.reviewsByTour
        ) {
          const saved = parsed as DemoState;
          // Las fechas se cuentan desde la primera visita. Si ya han pasado todas, no se podría reservar nada:
          // se empieza de nuevo.
          if (Object.values(saved.occurrencesByTour).flat().some((o) => Date.parse(o.startsAt) > Date.now())) {
            state = saved;
            return state;
          }
        }
      }
    } catch {
      // Modo privado o almacenamiento corrupto: se arranca limpio en memoria.
    }
  }
  state = createInitialDemoState();
  saveState();
  return state;
}

function saveState(): void {
  if (!state || !canUseStorage()) return;
  try {
    globalThis.localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  } catch {
    // Cuota llena o modo privado: la demo sigue funcionando en memoria.
  }
}

export function resetDemoState(): DemoState {
  state = createInitialDemoState();
  saveState();
  return state;
}

export function isDemoSignedOut(): boolean {
  return Boolean(loadState().signedOut);
}

function stripAccents(value: string | null | undefined): string {
  return String(value ?? '')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .trim();
}

function apiError(
  status: number,
  code: string,
  message: string,
  violations: FieldViolation[] = [],
): ApiError {
  return Object.assign(new Error(trError(code, message)), { status, code, violations });
}

function inBoundingBox(tour: Tour, [minLat, minLon, maxLat, maxLon]: BoundingBox): boolean {
  if (tour.latitude < minLat || tour.latitude > maxLat) return false;
  if (minLon <= maxLon) return tour.longitude >= minLon && tour.longitude <= maxLon;
  // Antimeridiano: cuando el recuadro cruza +-180 grados.
  return tour.longitude >= minLon || tour.longitude <= maxLon;
}

function addMinutes(startTime: string, durationMinutes: number): string {
  const [h, m] = String(startTime).split(':').map(Number);
  const total = ((h || 0) * 60 + (m || 0) + (durationMinutes || 60)) % (24 * 60);
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${pad(Math.floor(total / 60))}:${pad(total % 60)}:00`;
}

// --- Cuenta ---
export async function registerUser(payload: RegisterUserInput): Promise<User> {
  const s = loadState();
  s.user = {
    id: `demo-user-${Date.now()}`,
    username: payload.username?.trim() || 'viajero_demo',
    firstName: payload.firstName?.trim() || 'Viajero',
    lastName: payload.lastName?.trim() || 'Demo',
    secondLastName: payload.secondLastName?.trim() || null,
    email: payload.email?.trim() || 'viajero@globalest.app',
    role: payload.role === 'COMPANY' ? 'COMPANY' : 'TRAVELER',
    companyName: payload.role === 'COMPANY' ? payload.companyName?.trim() || 'Mi Empresa' : null,
    photo: null,
  };
  s.signedOut = false;
  saveState();
  return { ...s.user };
}

export async function loginUser(identifier: string, password: string): Promise<AuthTokens> {
  if (!identifier?.trim() || !password || String(password).length < 4) {
    throw apiError(401, 'INVALID_CREDENTIALS', 'Introduce un usuario y una contraseña de al menos 4 caracteres.');
  }
  const s = loadState();
  if (!s.user) s.user = { ...DEMO_USER };
  s.signedOut = false;
  saveState();
  return { accessToken: 'demo-access-token', refreshToken: 'demo-refresh-token' };
}

export async function logoutUser(): Promise<null> {
  const s = loadState();
  s.signedOut = true;
  saveState();
  return null;
}

export async function refreshTokens(): Promise<AuthTokens> {
  const s = loadState();
  if (s.signedOut) {
    throw apiError(401, 'UNAUTHORIZED', 'Sesión cerrada en modo demo.');
  }
  return { accessToken: 'demo-access-token', refreshToken: 'demo-refresh-token' };
}

export async function getMe(): Promise<User> {
  const s = loadState();
  if (s.signedOut || !s.user) {
    throw apiError(401, 'UNAUTHORIZED', 'Sesión no iniciada.');
  }
  return { ...s.user };
}

export async function updateMe(payload: UpdateProfileInput): Promise<User> {
  const s = loadState();
  if (!s.user) throw apiError(401, 'UNAUTHORIZED', 'Sesión no iniciada.');
  const { id, username: oldUsername } = s.user;
  const username = payload.username?.trim() || oldUsername;
  // El backend lee el nombre del autor de su cuenta; aquí cada tour y cada opinión guarda una copia.
  for (const tour of s.tours) if (tour.authorId === id) tour.authorUsername = username;
  for (const review of Object.values(s.reviewsByTour).flat()) {
    if (review.authorUsername === oldUsername) review.authorUsername = username;
  }
  s.user = {
    ...s.user,
    username,
    firstName: payload.firstName?.trim() ?? s.user.firstName,
    lastName: payload.lastName?.trim() ?? s.user.lastName,
    secondLastName: payload.secondLastName?.trim() || null,
    email: payload.email?.trim() ?? s.user.email,
    companyName: s.user.role === 'COMPANY' ? payload.companyName?.trim() ?? s.user.companyName : null,
  };
  saveState();
  return { ...s.user };
}

export async function changePassword(): Promise<null> {
  const s = loadState();
  s.signedOut = true;
  saveState();
  return null;
}

export async function deleteMyAccount(): Promise<null> {
  const s = loadState();
  for (const tour of s.tours.filter((t) => t.authorId === s.user.id)) removeTour(s, tour.id);
  s.bookings = [];
  s.signedOut = true;
  s.user = { ...DEMO_USER };
  saveState();
  return null;
}

export async function uploadMyPhoto(): Promise<User> {
  const s = loadState();
  if (!s.user) throw apiError(401, 'UNAUTHORIZED', 'Sesión no iniciada.');
  s.user = { ...s.user, photo: null };
  saveState();
  return { ...s.user };
}

export async function removeMyPhoto(): Promise<User> {
  const s = loadState();
  if (!s.user) throw apiError(401, 'UNAUTHORIZED', 'Sesión no iniciada.');
  s.user = { ...s.user, photo: null };
  saveState();
  return { ...s.user };
}

// --- Tours ---
export async function getMapTours({ box, q, category }: TourMapQuery): Promise<TourMapResponse> {
  const s = loadState();
  const needle = stripAccents(q);
  const cat = stripAccents(category);

  const filtered = s.tours.filter((tour) => {
    if (box && !inBoundingBox(tour, box)) return false;
    if (cat && !(tour.categories ?? []).some((c) => stripAccents(c) === cat)) return false;
    if (needle) {
      if (needle.startsWith('@')) {
        return stripAccents(tour.authorUsername).includes(needle.slice(1));
      }
      const haystack = stripAccents(
        `${tour.name} ${tour.description} ${tour.authorUsername} ${(tour.categories ?? []).join(' ')}`,
      );
      if (!haystack.includes(needle)) return false;
    }
    return true;
  });

  filtered.sort((a, b) => Number(Boolean(b.promoted)) - Number(Boolean(a.promoted)));
  return { total: filtered.length, tours: filtered.map((t) => ({ ...t })) };
}

export async function getTour(id: string): Promise<Tour> {
  const s = loadState();
  const tour = s.tours.find((t) => t.id === id);
  if (!tour) throw apiError(404, 'TOUR_NOT_FOUND', 'No se encontró este tour en la demo.');
  s.historyIds = [tour.id, ...s.historyIds.filter((existing) => existing !== tour.id)].slice(0, 12);
  saveState();
  return { ...tour };
}

export async function getTourQuietly(id: string): Promise<Tour> {
  const s = loadState();
  const tour = s.tours.find((t) => t.id === id);
  if (!tour) throw apiError(404, 'TOUR_NOT_FOUND', 'No se encontró este tour en la demo.');
  return { ...tour };
}

export async function getTourHistory(): Promise<Tour[]> {
  const s = loadState();
  return s.historyIds
    .map((id) => s.tours.find((t) => t.id === id))
    .filter((t): t is Tour => Boolean(t))
    .map((t) => ({ ...t }));
}

export async function getMyTours(): Promise<Tour[]> {
  const s = loadState();
  if (s.signedOut || !s.user) return [];
  return s.tours.filter((t) => t.authorId === s.user.id).map((t) => ({ ...t }));
}

export async function createTour(payload: CreateTourInput): Promise<Tour> {
  const s = loadState();
  if (s.signedOut || !s.user) throw apiError(401, 'UNAUTHORIZED', 'Entra en tu cuenta para publicar.');

  const id = `demo-tour-${Date.now()}`;
  const capacity = Math.max(1, Number(payload.capacity) || 10);
  const durationMinutes = Math.max(15, Number(payload.durationMinutes) || 120);
  const tour: Tour = {
    id,
    name: payload.name.trim(),
    description: payload.description.trim(),
    price: Number(payload.price) || 0,
    durationMinutes,
    capacity,
    latitude: Number(payload.latitude),
    longitude: Number(payload.longitude),
    categories: Array.isArray(payload.categories) ? [...payload.categories] : [],
    stops: Array.isArray(payload.stops)
      ? payload.stops.map((st, i) => ({
          position: i + 1,
          name: st.name,
          description: st.description ?? null,
          latitude: Number(st.latitude),
          longitude: Number(st.longitude),
        }))
      : [],
    imageUrls: Array.isArray(payload.imageUrls) && payload.imageUrls.length > 0 ? [...payload.imageUrls] : [],
    promoted: Boolean(payload.promoted),
    authorId: s.user.id,
    authorUsername: s.user.username,
    authorPhoto: s.user.photo,
    authorRole: s.user.role,
  };

  s.tours = [tour, ...s.tours];
  s.reviewsByTour[id] = [];
  s.occurrencesByTour[id] = [
    buildOccurrence({
      id: `${id}-occ-1`,
      tourId: id,
      daysAhead: 3,
      startTime: '11:00',
      durationMinutes,
      timeZone: Intl.DateTimeFormat().resolvedOptions().timeZone || 'Europe/Madrid',
      capacity,
      availableSeats: capacity,
    }),
  ];
  saveState();
  return { ...tour };
}

function removeTour(s: DemoState, id: string): void {
  s.tours = s.tours.filter((t) => t.id !== id);
  delete s.occurrencesByTour[id];
  delete s.reviewsByTour[id];
  s.historyIds = s.historyIds.filter((h) => h !== id);
  for (const b of s.bookings) if (b.tourId === id) b.tourRemoved = true;
}

/** Cancela las reservas confirmadas de esas salidas, con el motivo que vería el viajero. */
function cancelBookingsOf(s: DemoState, occurrences: TourOccurrence[], reason: string, forceMajeure?: ForceMajeureInput): void {
  const ids = new Set(occurrences.map((o) => o.id));
  for (const b of s.bookings) {
    if (b.status !== 'CONFIRMED' || !b.departure || !ids.has(b.departure.occurrenceId)) continue;
    b.status = 'CANCELLED';
    b.cancelledAt = new Date(Date.now()).toISOString();
    b.cancelReason = forceMajeure ? 'FORCE_MAJEURE' : reason;
    b.cancelCategory = forceMajeure?.category ?? null;
  }
}

const hasStarted = (o: TourOccurrence): boolean => Date.parse(o.startsAt) <= Date.now();
const hasEnded = (o: TourOccurrence): boolean =>
  Date.parse(zonedInstant(o.date, o.endTime, o.timeZone)) <= Date.now();
const departureInProgress = (): ApiError =>
  apiError(409, 'DEPARTURE_IN_PROGRESS', 'Hay una salida que ya ha empezado. Espera a que termine.');

/** La misma regla que AuthorCancellationPolicy en el backend. */
function checkNotice(occurrences: TourOccurrence[], forceMajeure?: ForceMajeureInput): void {
  const seats = occurrences
    .filter((o) => needsForceMajeure(o))
    .reduce((total, o) => total + o.capacity - o.availableSeats, 0);
  if (seats > 0 && !forceMajeure) {
    throw apiError(
      409,
      'FORCE_MAJEURE_REQUIRED',
      `Faltan menos de 7 días y hay ${seats === 1 ? '1 plaza reservada' : `${seats} plazas reservadas`}. Solo se puede cancelar por causa mayor.`,
    );
  }
}

export async function withdrawTour(id: string, forceMajeure?: ForceMajeureInput): Promise<null> {
  const s = loadState();
  const pending = (s.occurrencesByTour[id] ?? []).filter((o) => !hasEnded(o));
  if (pending.some((o) => hasStarted(o) && o.availableSeats < o.capacity)) throw departureInProgress();
  const upcoming = pending.filter((o) => !hasStarted(o));
  checkNotice(upcoming, forceMajeure);
  cancelBookingsOf(s, upcoming, 'TOUR_UNAVAILABLE', forceMajeure);
  removeTour(s, id);
  saveState();
  return null;
}

export async function cancelOccurrence(tourId: string, occurrenceId: string, forceMajeure?: ForceMajeureInput): Promise<null> {
  const s = loadState();
  const occurrence = (s.occurrencesByTour[tourId] ?? []).find((o) => o.id === occurrenceId);
  if (!occurrence) throw apiError(404, 'OCCURRENCE_NOT_FOUND', 'Esa salida ya no está disponible.');
  if (hasStarted(occurrence)) throw departureInProgress();
  checkNotice([occurrence], forceMajeure);
  cancelBookingsOf(s, [occurrence], 'DEPARTURE_CANCELLED', forceMajeure);
  s.occurrencesByTour[tourId] = s.occurrencesByTour[tourId].filter((o) => o.id !== occurrenceId);
  saveState();
  return null;
}

// --- Lugares ---
export async function findPlace(text: string): Promise<Place | null> {
  const needle = stripAccents(text);
  if (!needle) return null;
  const exact = DEMO_PLACES.find((p) => stripAccents(p.name) === needle);
  if (exact) return { ...exact };
  const partial = DEMO_PLACES.find(
    (p) => stripAccents(p.name).includes(needle) || needle.includes(stripAccents(p.name)),
  );
  return partial ? { ...partial } : null;
}

// --- Horarios y reseñas ---
export async function getOccurrences(tourId: string): Promise<TourOccurrence[]> {
  const s = loadState();
  return (s.occurrencesByTour[tourId] ?? []).map((o) => ({ ...o }));
}

export async function addOccurrence(tourId: string, payload: CreateOccurrenceInput): Promise<TourOccurrence> {
  const s = loadState();
  const tour = s.tours.find((t) => t.id === tourId);
  if (!tour) throw apiError(404, 'TOUR_NOT_FOUND', 'Tour no encontrado.');

  const date = payload.date;
  const startTime = payload.startTime?.length === 5 ? `${payload.startTime}:00` : payload.startTime || '10:00:00';
  const endTime = payload.endTime
    ? (payload.endTime.length === 5 ? `${payload.endTime}:00` : payload.endTime)
    : addMinutes(startTime, tour.durationMinutes);
  const capacity = Math.max(1, Number(payload.capacity) || tour.capacity);
  if (s.occurrencesByTour[tourId]?.some((o) => o.date === date && o.startTime === startTime)) {
    throw apiError(409, 'DUPLICATE_OCCURRENCE', 'Este tour ya tiene una salida ese día a esa hora.');
  }
  const timeZone = Intl.DateTimeFormat().resolvedOptions().timeZone || 'Europe/Madrid';
  const occ: TourOccurrence = {
    id: `${tourId}-occ-${Date.now()}`,
    tourId,
    date,
    startTime,
    endTime,
    startsAt: zonedInstant(date, startTime, timeZone),
    timeZone,
    capacity,
    availableSeats: capacity,
  };
  s.occurrencesByTour[tourId] = [...(s.occurrencesByTour[tourId] ?? []), occ];
  saveState();
  return { ...occ };
}

export async function getReviews(tourId: string): Promise<TourReviewsSummary> {
  const s = loadState();
  const reviews = (s.reviewsByTour[tourId] ?? []).map((r) => ({ ...r }));
  const totalReviews = reviews.length;
  const averageRating =
    totalReviews === 0 ? 0 : reviews.reduce((acc, r) => acc + Number(r.rating || 0), 0) / totalReviews;
  return { averageRating, totalReviews, reviews };
}

export async function createReview(tourId: string, payload: CreateReviewInput): Promise<Review> {
  const s = loadState();
  if (s.signedOut || !s.user) throw apiError(401, 'UNAUTHORIZED', 'Entra en tu cuenta para opinar.');
  const review: Review = {
    id: `rev-${Date.now()}`,
    authorUsername: s.user.username,
    authorPhoto: s.user.photo,
    rating: Math.max(1, Math.min(5, Number(payload.rating) || 5)),
    comment: payload.comment?.trim() || null,
    createdAt: new Date().toISOString(),
  };
  s.reviewsByTour[tourId] = [review, ...(s.reviewsByTour[tourId] ?? [])];
  saveState();
  return { ...review };
}

// --- Reservas ---
export async function createBooking(
  { occurrenceId, seats }: CreateBookingInput,
  idempotencyKey?: string,
): Promise<Booking> {
  const s = loadState();
  if (s.signedOut || !s.user) throw apiError(401, 'UNAUTHORIZED', 'Entra en tu cuenta para reservar.');

  if (idempotencyKey && s.idempotency[idempotencyKey]) {
    const existing = s.bookings.find((b) => b.id === s.idempotency[idempotencyKey]);
    if (existing) return { ...existing };
  }

  let matchedTour: Tour | null = null;
  let matchedOcc: TourOccurrence | null = null;
  for (const tour of s.tours) {
    const occ = (s.occurrencesByTour[tour.id] ?? []).find((o) => o.id === occurrenceId);
    if (occ) {
      matchedTour = tour;
      matchedOcc = occ;
      break;
    }
  }
  if (!matchedTour || !matchedOcc) {
    throw apiError(404, 'OCCURRENCE_NOT_FOUND', 'Esa salida ya no está disponible.');
  }

  const wanted = Math.max(1, Number(seats) || 1);
  if (matchedOcc.availableSeats < wanted) {
    throw apiError(409, 'INSUFFICIENT_CAPACITY', 'No quedan suficientes plazas libres en esa salida.');
  }

  matchedOcc.availableSeats -= wanted;
  const departure: BookedDeparture = {
    occurrenceId: matchedOcc.id,
    date: matchedOcc.date,
    startTime: matchedOcc.startTime,
    endTime: matchedOcc.endTime,
    timeZone: matchedOcc.timeZone,
    startsAt: matchedOcc.startsAt,
  };
  const booking: Booking = {
    id: `demo-booking-${Date.now()}`,
    tourId: matchedTour.id,
    tourName: matchedTour.name,
    tourRemoved: false,
    departure,
    seats: wanted,
    totalPrice: Number(matchedTour.price) * wanted,
    status: 'CONFIRMED',
    cancellableUntil: new Date(Date.parse(matchedOcc.startsAt) - DAY_MS).toISOString(),
    createdAt: new Date().toISOString(),
  };
  s.bookings = [booking, ...s.bookings];
  if (idempotencyKey) s.idempotency[idempotencyKey] = booking.id;
  saveState();
  return { ...booking };
}

export async function getMyBookings(): Promise<Booking[]> {
  const s = loadState();
  if (s.signedOut || !s.user) return [];
  return s.bookings.map((b) => ({ ...b, departure: b.departure ? { ...b.departure } : null }));
}

export async function cancelBooking(id: string): Promise<Booking> {
  const s = loadState();
  const booking = s.bookings.find((b) => b.id === id);
  if (!booking) throw apiError(404, 'BOOKING_NOT_FOUND', 'Reserva no encontrada.');
  if (booking.status !== 'CONFIRMED') return { ...booking };

  if (booking.departure && !canStillCancel(booking.departure)) {
    throw apiError(409, 'BOOKING_CANCELLATION_NOT_ALLOWED', 'Solo se puede cancelar hasta 24 horas antes de la salida.');
  }

  booking.status = 'CANCELLED';
  booking.cancelledAt = new Date(Date.now()).toISOString();
  booking.cancelReason = 'TRAVELER_CANCELLED';
  booking.cancelCategory = null;
  const occId = booking.departure?.occurrenceId;
  const occ = occId ? (s.occurrencesByTour[booking.tourId] ?? []).find((o) => o.id === occId) : undefined;
  if (occ) occ.availableSeats = Math.min(occ.capacity, occ.availableSeats + booking.seats);
  saveState();
  return { ...booking };
}

// --- Fotos ---
export async function uploadImage(): Promise<UploadedMedia> {
  return { url: DEMO_PLACEHOLDER_PHOTO };
}
