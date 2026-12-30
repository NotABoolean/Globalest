import Constants from 'expo-constants';
import { Platform } from 'react-native';
import * as demoApi from './demo/demoApi';
import { lang, tr, trError, trField } from './i18n';
import type { BoundingBox } from './map/box';
import { inTurn } from './tokenStore';

// --- Tipos del contrato con el backend (DTOs) ---
export type UserRole = 'TRAVELER' | 'COMPANY';
export type User = {
  id: string;
  username: string;
  firstName: string;
  lastName: string;
  secondLastName: string | null;
  email: string;
  role: UserRole;
  companyName: string | null;
  photo: string | null;
  createdOn?: string;
};
export type RegisterUserInput = {
  username: string;
  firstName: string;
  lastName: string;
  secondLastName?: string | null;
  email: string;
  password: string;
  role: UserRole;
  companyName?: string | null;
};
export type UpdateProfileInput = {
  username: string;
  firstName: string;
  lastName: string;
  secondLastName?: string | null;
  email: string;
  companyName?: string | null;
  currentPassword?: string | null;
};
export type AuthTokens = { accessToken: string; refreshToken: string | null };

export type PhotoSize = 'mini' | 'media';
export type FieldViolation = { field: string; message: string };
export type ApiError = Error & { status?: number; code: string; violations?: FieldViolation[] };
export type UploadedMedia = { url: string };

export type TourStop = {
  position: number;
  name: string;
  description: string | null;
  latitude: number;
  longitude: number;
};
export type TourStopInput = {
  name: string;
  description?: string | null;
  latitude: number;
  longitude: number;
};
export type TourPin = {
  id: string;
  name: string;
  price: number;
  durationMinutes: number;
  latitude: number;
  longitude: number;
  capacity: number;
  promoted: boolean;
  categories: string[];
  imageUrls: string[];
};
export type Tour = TourPin & {
  authorId: string;
  authorUsername: string | null;
  authorPhoto: string | null;
  authorRole?: UserRole;
  description: string;
  stops: TourStop[];
  createdAt?: string;
  updatedAt?: string;
};
export type CreateTourInput = {
  name: string;
  description: string;
  price: number;
  durationMinutes: number;
  latitude: number;
  longitude: number;
  capacity: number;
  promoted?: boolean;
  categories?: string[];
  imageUrls?: string[];
  stops?: TourStopInput[];
};
export type TourMapQuery = { box: BoundingBox; q?: string; category?: string };
export type TourMapResponse = { total: number; tours: TourPin[] };
export type Place = { name: string; lat: number; lon: number; radiusMeters: number };

export type TourOccurrence = {
  id: string;
  tourId: string;
  date: string;
  startTime: string;
  endTime: string;
  capacity: number;
  availableSeats: number;
  timeZone: string;
  startsAt: string;
};
export type CreateOccurrenceInput = {
  date: string;
  startTime: string;
  endTime: string;
  capacity: number;
};
export type Review = {
  id: string;
  tourId?: string;
  userId?: string | null;
  authorUsername: string | null;
  authorPhoto: string | null;
  rating: number;
  comment: string | null;
  createdAt: string;
};
export type TourReviewsSummary = { averageRating: number; totalReviews: number; reviews: Review[] };
export type CreateReviewInput = { rating: number; comment?: string | null };
export type BookedDeparture = {
  occurrenceId: string;
  date: string;
  startTime: string;
  endTime: string;
  timeZone: string;
  startsAt: string;
};
/** Los motivos de causa mayor que puede alegar quien organiza el tour. */
export type CancellationCategory = 'WEATHER' | 'SAFETY' | 'AUTHORITY' | 'PERSONAL' | 'OTHER';
/** La nota es interna: el viajero solo ve la categoría. Con OTHER es obligatoria. */
export type ForceMajeureInput = { category: CancellationCategory; note?: string };
export type BookingStatus = 'CONFIRMED' | 'CANCELLED';
export type Booking = {
  id: string;
  tourId: string;
  tourName: string | null;
  tourRemoved: boolean;
  departure: BookedDeparture | null;
  userId?: string;
  seats: number;
  totalPrice: number;
  status: BookingStatus;
  createdAt: string;
  updatedAt?: string;
  cancellableUntil: string | null;
  cancelledAt?: string | null;
  // Texto y no una lista cerrada: el servidor puede añadir motivos que esta versión no conozca.
  cancelReason?: string | null;
  cancelCategory?: string | null;
};
export type CreateBookingInput = { occurrenceId: string; seats: number };

type CallOptions = {
  method?: string;
  body?: unknown;
  headers?: Record<string, string>;
  credentials?: RequestCredentials;
  timeoutMs?: number;
  signal?: AbortSignal;
  retryAsGuest?: boolean;
};

type ErrorPayload = {
  errorCode?: string;
  detail?: string;
  title?: string;
  violations?: unknown;
};

function createApiError(
  message: string,
  code: string,
  status?: number,
  violations?: FieldViolation[],
): ApiError {
  return Object.assign(new Error(message), {
    code,
    ...(status !== undefined ? { status } : {}),
    ...(violations !== undefined ? { violations } : {}),
  });
}

// Este archivo reúne todas las llamadas al backend. Las pantallas no hacen fetch por su cuenta: usan
// estas funciones. API_URL es la dirección del backend.
const IS_DEV = typeof __DEV__ !== 'undefined' ? __DEV__ : process.env.NODE_ENV !== 'production';
export const DEMO_MODE = process.env.EXPO_PUBLIC_DEMO_MODE === 'true';
export const API_URL = resolveApiUrl();

function resolveApiUrl(): string {
  if (DEMO_MODE) return '';
  const configured = process.env.EXPO_PUBLIC_API_URL?.trim();
  if (configured) {
    if (!IS_DEV && !configured.startsWith('https://')) {
      throw new Error('EXPO_PUBLIC_API_URL debe usar https:// en producción.');
    }
    return configured.replace(/\/+$/, '');
  }
  if (!IS_DEV) {
    throw new Error('Falta EXPO_PUBLIC_API_URL en producción.');
  }
  return defaultApiUrl();
}

/**
 * En el navegador el backend está en "localhost". En un móvil, "localhost" es el propio móvil, así que
 * se usa la dirección del ordenador que está sirviendo la aplicación.
 */
function defaultApiUrl(): string {
  const devHost = Constants.expoConfig?.hostUri?.split(':')[0];
  return Platform.OS !== 'web' && devHost ? `http://${devHost}:8080` : 'http://localhost:8080';
}

/**
 * El backend guarda cada foto subida con la dirección que usó quien la subió, que desde un ordenador es
 * "localhost" y desde un móvil otra. Esta función la cambia por la del backend actual, para que se vea
 * en todos los dispositivos. Las fotos de otras webs no se tocan.
 *
 * "size" pide una copia reducida: 'mini' para pines y filas de lista, 'media' para tarjetas grandes.
 */
export function imageUrl(url: string | null | undefined, size?: PhotoSize): string | null | undefined {
  if (!url) return url;
  if (!DEMO_MODE && /^https?:\/\/[^/]+\/api\/v1\/media\/tours\//.test(url)) {
    const own = url.replace(/^https?:\/\/[^/]+(?=\/api\/v1\/media\/tours\/)/, API_URL);
    return size ? `${own}?size=${size}` : own;
  }
  // Unsplash (las fotos de la demo) también da copias reducidas: 256 px, como las 'mini' del backend.
  if (size === 'mini' && url.startsWith('https://images.unsplash.com/')) return url.replace(/([?&]w=)\d+/, '$1256');
  return /^https:\/\//.test(url) ? url : null;
}

/** La foto de perfil de alguien, a partir del nombre de archivo que guarda el backend. */
export const profilePhotoUrl = (photo: string | null | undefined): string | null =>
  photo && !DEMO_MODE ? `${API_URL}/api/v1/media/tours/${photo}?size=mini` : null;

// --- Tokens de la sesión ---
// El token de acceso dura 15 minutos. El de renovación sirve para pedir otro sin volver a entrar. En la
// web no lo tenemos (refreshToken es null): va en una cookie que solo manejan el navegador y el backend.
const IS_WEB = Platform.OS === 'web';
let tokens: AuthTokens | null = null;
let refreshing: Promise<AuthTokens> | null = null; // renovación en marcha, para no lanzar dos a la vez
let onTokensChange: (next: AuthTokens | null) => void = () => {};

export function setTokens(next: AuthTokens | null): void {
  tokens = next;
}

/** session.tsx se apunta aquí para guardar los tokens nuevos o cerrar la sesión si caducan. */
export function listenTokens(listener: (next: AuthTokens | null) => void): void {
  onTokensChange = listener;
}

/**
 * Cambia el token de renovación por una pareja nueva; el viejo deja de servir. Si varias peticiones
 * lo necesitan a la vez, todas esperan a la misma renovación.
 */
export function refreshTokens(refreshToken: string | null | undefined = tokens?.refreshToken): Promise<AuthTokens> {
  if (DEMO_MODE) {
    return demoApi.refreshTokens().then((next) => {
      tokens = next;
      onTokensChange(tokens);
      return tokens;
    });
  }
  refreshing ??= inTurn(() =>
    call<AuthTokens>('/api/v1/auth/refresh', {
      method: 'POST',
      body: IS_WEB ? undefined : { refreshToken },
    }),
  )
    .then((next) => {
      tokens = { accessToken: next.accessToken, refreshToken: next.refreshToken };
      onTokensChange(tokens);
      return tokens;
    })
    .catch((err: unknown) => {
      // Un 4xx significa que el servidor ya no acepta la sesión. Si es un fallo de red, se conserva.
      const status = typeof err === 'object' && err !== null && 'status' in err ? Number(err.status) : NaN;
      if (status >= 400 && status < 500) {
        tokens = null;
        onTokensChange(null);
      }
      throw err;
    })
    .finally(() => {
      refreshing = null;
    });
  return refreshing;
}

/**
 * Lee la respuesta del backend. Si todo fue bien devuelve los datos. Si hubo un error, lanza un Error
 * con el código (code), el texto (message) y los campos incorrectos (violations) para enseñarlos.
 */
async function readResponse<T>(res: Response): Promise<T> {
  if (res.status === 204) return null as T;

  const text = await res.text();
  let data: unknown = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    // No era JSON: se trata como una respuesta vacía.
  }

  if (!res.ok) {
    const payload = (data && typeof data === 'object' ? data : null) as ErrorPayload | null;
    const violations = Array.isArray(payload?.violations)
      ? payload.violations.map((v: FieldViolation) => ({ ...v, message: trField(v.message) }))
      : [];
    throw createApiError(
      trError(payload?.errorCode, payload?.detail || payload?.title),
      payload?.errorCode || `HTTP_${res.status}`,
      res.status,
      violations,
    );
  }
  return data as T;
}

/** Hace una petición con timeout. "credentials: include" envía la cookie de invitado en web. */
async function call<T>(
  path: string,
  { method = 'GET', body, headers = {}, credentials = 'include', timeoutMs = 15000, signal }: CallOptions = {},
): Promise<T> {
  const isForm = body instanceof FormData;
  const controller = !signal && typeof AbortController !== 'undefined' ? new AbortController() : null;
  const timer = controller && timeoutMs > 0 ? setTimeout(() => controller.abort(), timeoutMs) : null;
  let res: Response;
  try {
    res = await fetch(`${API_URL}${path}`, {
      method,
      credentials,
      signal: signal ?? controller?.signal,
      headers: {
        ...(body !== undefined && !isForm ? { 'Content-Type': 'application/json' } : {}),
        // Le dice al backend que use la cookie. Los móviles envían el token en los datos.
        ...(IS_WEB ? { 'X-Globalest-Client': 'web' } : {}),
        'Accept-Language': lang,
        ...headers,
      },
      body: body === undefined ? undefined : isForm ? body : JSON.stringify(body),
    });
  } catch (cause) {
    const timedOut = Boolean(cause instanceof Error && cause.name === 'AbortError' && controller?.signal?.aborted);
    throw createApiError(
      timedOut
        ? tr('El servidor ha tardado demasiado en responder. Inténtalo de nuevo.')
        : tr('No hay conexión con Globalest. Comprueba que el backend está en marcha.'),
      timedOut ? 'TIMEOUT' : 'NETWORK',
    );
  } finally {
    if (timer) clearTimeout(timer);
  }
  return readResponse<T>(res);
}

/**
 * Como call(), pero demostrando quién eres. Si el token de acceso ha caducado (401), lo renueva y
 * repite la petición una vez. Si ya no se puede renovar, solo las lecturas GET siguen como invitado;
 * las mutaciones (POST/PUT/PATCH/DELETE) propagan el error de sesión.
 */
async function request<T>(path: string, options: CallOptions = {}): Promise<T> {
  const method = (options.method ?? 'GET').toUpperCase();
  const retryAsGuest = options.retryAsGuest ?? method === 'GET';
  const send = () =>
    call<T>(path, {
      ...options,
      headers: {
        ...options.headers,
        ...(tokens ? { Authorization: `Bearer ${tokens.accessToken}` } : {}),
      },
    });
  try {
    return await send();
  } catch (err) {
    const status = typeof err === 'object' && err !== null && 'status' in err ? err.status : undefined;
    if (status !== 401 || !tokens) throw err;
    await refreshTokens().catch((refreshErr) => {
      if (tokens || !retryAsGuest) throw refreshErr;
    });
    return send();
  }
}

/** Crea una clave única por cada intento de reserva. Si la misma clave llega dos veces, el backend
 * entiende que es el mismo intento y no reserva de nuevo. */
export function newIdempotencyKey(): string {
  return (
    globalThis.crypto?.randomUUID?.() ||
    `idem-${Date.now()}-${Math.random().toString(36).slice(2)}`
  );
}

/** Convierte { q: 'tapas', category: '' } en "?q=tapas": los campos vacíos no se envían. */
function query(params: Record<string, string | number | undefined>): string {
  const filled = Object.entries(params).filter(
    (entry): entry is [string, string | number] => entry[1] !== undefined && String(entry[1]).trim() !== '',
  );
  return `?${new URLSearchParams(filled.map(([k, v]) => [k, String(v).trim()]))}`;
}

// --- Cuenta ---
export const registerUser = (payload: RegisterUserInput): Promise<User> =>
  DEMO_MODE ? demoApi.registerUser(payload) : call<User>('/api/v1/users/register', { method: 'POST', body: payload });
export const loginUser = (identifier: string, password: string): Promise<AuthTokens> =>
  DEMO_MODE
    ? demoApi.loginUser(identifier, password)
    : call<AuthTokens>('/api/v1/auth/login', { method: 'POST', body: { identifier, password } });
export const logoutUser = (refreshToken?: string | null): Promise<null> =>
  DEMO_MODE
    ? demoApi.logoutUser()
    : call<null>('/api/v1/auth/logout', { method: 'POST', body: IS_WEB ? undefined : { refreshToken } });
export const getMe = (): Promise<User> => (DEMO_MODE ? demoApi.getMe() : request<User>('/api/v1/users/me'));
export const updateMe = (payload: UpdateProfileInput): Promise<User> =>
  DEMO_MODE ? demoApi.updateMe(payload) : request<User>('/api/v1/users/me', { method: 'PUT', body: payload });
/** Cierra todas las sesiones, también esta: después hay que volver a entrar con la nueva. */
export const changePassword = (currentPassword: string, newPassword: string): Promise<null> =>
  DEMO_MODE
    ? demoApi.changePassword()
    : request<null>('/api/v1/users/me/password', { method: 'PUT', body: { currentPassword, newPassword } });
/** Elimina la cuenta para siempre, con sus tours y sus reservas. */
export const deleteMyAccount = (currentPassword: string): Promise<null> =>
  DEMO_MODE
    ? demoApi.deleteMyAccount()
    : request<null>('/api/v1/users/me/delete', { method: 'POST', body: { currentPassword } });
export const uploadMyPhoto = (formData: FormData): Promise<User> =>
  DEMO_MODE ? demoApi.uploadMyPhoto() : request<User>('/api/v1/users/me/photo', { method: 'POST', body: formData });
export const removeMyPhoto = (): Promise<User> =>
  DEMO_MODE ? demoApi.removeMyPhoto() : request<User>('/api/v1/users/me/photo', { method: 'DELETE' });

// --- Tours ---
/**
 * Los tours de un recuadro del mapa, [latMin, lonMin, latMax, lonMax], de más a menos importante.
 * Devuelve { total, tours }: cada tour trae solo lo que cabe en un pin y en una tarjeta. Si "total" es
 * mayor que los que llegan, al acercarse saldrán más.
 */
export const getMapTours = ({ box: [minLat, minLon, maxLat, maxLon], q, category }: TourMapQuery): Promise<TourMapResponse> =>
  DEMO_MODE
    ? demoApi.getMapTours({ box: [minLat, minLon, maxLat, maxLon], q, category })
    : request<TourMapResponse>(`/api/v1/tours/map${query({ minLat, minLon, maxLat, maxLon, limit: 300, q, category })}`);

const pathPart = (value: string | number): string => encodeURIComponent(String(value));

export const getTour = (id: string): Promise<Tour> =>
  DEMO_MODE ? demoApi.getTour(id) : request<Tour>(`/api/v1/tours/${pathPart(id)}`);

/** La ficha sin enviar quién eres. Así, leer el nombre de un tour no lo apunta en tu historial. */
export const getTourQuietly = (id: string): Promise<Tour> =>
  DEMO_MODE ? demoApi.getTourQuietly(id) : call<Tour>(`/api/v1/tours/${pathPart(id)}`, { credentials: 'omit' });

export const getTourHistory = (): Promise<Tour[]> =>
  DEMO_MODE ? demoApi.getTourHistory() : request<Tour[]>('/api/v1/tours/history');
export const getMyTours = (): Promise<Tour[]> =>
  DEMO_MODE ? demoApi.getMyTours() : request<Tour[]>('/api/v1/tours/mine');
export const createTour = (payload: CreateTourInput): Promise<Tour> =>
  DEMO_MODE ? demoApi.createTour(payload) : request<Tour>('/api/v1/tours', { method: 'POST', body: payload });
/** Lo retira para siempre y cancela sus reservas próximas. Si alguna es en menos de 7 días, pide causa mayor. */
export const withdrawTour = (id: string, forceMajeure?: ForceMajeureInput): Promise<null> =>
  DEMO_MODE
    ? demoApi.withdrawTour(id, forceMajeure)
    : request<null>(`/api/v1/tours/${pathPart(id)}/withdraw`, { method: 'POST', body: forceMajeure });

/**
 * Busca un lugar por su nombre. Devuelve { name, lat, lon, radiusMeters }, o null si no existe. Solo se
 * llama al pulsar "Buscar", nunca mientras se escribe.
 */
export const findPlace = (text: string): Promise<Place | null> =>
  DEMO_MODE
    ? demoApi.findPlace(text)
    : call<Place>(`/api/v1/places${query({ q: text })}`).catch((err: unknown) => {
        if (err instanceof Error && 'code' in err && err.code === 'PLACE_NOT_FOUND') return null;
        throw err;
      });

// --- Horarios y reseñas ---
export const getOccurrences = (tourId: string): Promise<TourOccurrence[]> =>
  DEMO_MODE ? demoApi.getOccurrences(tourId) : request<TourOccurrence[]>(`/api/v1/tours/${pathPart(tourId)}/occurrences`);
export const addOccurrence = (tourId: string, payload: CreateOccurrenceInput): Promise<TourOccurrence> =>
  DEMO_MODE
    ? demoApi.addOccurrence(tourId, payload)
    : request<TourOccurrence>(`/api/v1/tours/${pathPart(tourId)}/occurrences`, { method: 'POST', body: payload });
/** Cancela una fecha y sus reservas. Pide causa mayor con el mismo criterio que withdrawTour. */
export const cancelOccurrence = (tourId: string, occurrenceId: string, forceMajeure?: ForceMajeureInput): Promise<null> =>
  DEMO_MODE
    ? demoApi.cancelOccurrence(tourId, occurrenceId, forceMajeure)
    : request<null>(`/api/v1/tours/${pathPart(tourId)}/occurrences/${pathPart(occurrenceId)}/cancel`, {
        method: 'POST',
        body: forceMajeure,
      });
export const getReviews = (tourId: string): Promise<TourReviewsSummary> =>
  DEMO_MODE ? demoApi.getReviews(tourId) : request<TourReviewsSummary>(`/api/v1/tours/${pathPart(tourId)}/reviews`);
export const createReview = (tourId: string, payload: CreateReviewInput): Promise<Review> =>
  DEMO_MODE
    ? demoApi.createReview(tourId, payload)
    : request<Review>(`/api/v1/tours/${pathPart(tourId)}/reviews`, { method: 'POST', body: payload });

// --- Reservas ---
// La clave de idempotencia viaja en una cabecera, no dentro de los datos.
export const createBooking = (payload: CreateBookingInput, idempotencyKey: string): Promise<Booking> =>
  DEMO_MODE
    ? demoApi.createBooking(payload, idempotencyKey)
    : request<Booking>('/api/v1/bookings', {
        method: 'POST',
        body: payload,
        headers: { 'Idempotency-Key': idempotencyKey },
      });
export const getMyBookings = (): Promise<Booking[]> =>
  DEMO_MODE ? demoApi.getMyBookings() : request<Booking[]>('/api/v1/bookings/me');
export const cancelBooking = (id: string): Promise<Booking> =>
  DEMO_MODE ? demoApi.cancelBooking(id) : request<Booking>(`/api/v1/bookings/${pathPart(id)}/cancel`, { method: 'POST' });

// --- Fotos ---
export const uploadImage = (formData: FormData): Promise<UploadedMedia> =>
  DEMO_MODE ? demoApi.uploadImage() : request<UploadedMedia>('/api/v1/media/tours', { method: 'POST', body: formData });

// --- Asistente (en pruebas) ---
export type TourRecommendation = {
  tour: Pick<Tour, 'id' | 'name' | 'price' | 'durationMinutes' | 'imageUrls'>;
  reason: string | null;
  quote: string | null;
};
export type AssistantAnswer = {
  route: 'SEARCH' | 'MODEL' | 'NOTHING';
  remainingToday: number;
  recommendations: TourRecommendation[];
};
/** Solo en la web, y solo si se enciende a propósito. La demo no tiene servidor que pregunte a la IA. */
export const ASSISTANT_ENABLED = IS_WEB && !DEMO_MODE && process.env.EXPO_PUBLIC_ASSISTANT === 'true';
// El backend espera a la IA hasta 15 segundos: aquí se le deja algo más, para recibir su explicación.
export const recommendTours = (query: string, language: string): Promise<AssistantAnswer> =>
  request<AssistantAnswer>('/api/v1/assistant/recommendations', {
    method: 'POST',
    body: { query, language },
    timeoutMs: 20000,
  });
export const getAssistantUsage = (): Promise<{ remainingToday: number }> => request('/api/v1/assistant/usage');
