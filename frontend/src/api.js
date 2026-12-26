import Constants from 'expo-constants';
import { Platform } from 'react-native';
import { lang, tr, trError, trField } from './i18n';
import { inTurn } from './tokenStore';

// Este archivo reúne todas las llamadas al backend. Las pantallas no hacen fetch por su cuenta: usan
// estas funciones. API_URL es la dirección del backend.
const IS_DEV = typeof __DEV__ !== 'undefined' ? __DEV__ : process.env.NODE_ENV !== 'production';
export const API_URL = resolveApiUrl();

function resolveApiUrl() {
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
function defaultApiUrl() {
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
export function imageUrl(url, size) {
  if (!url) return url;
  if (/^https?:\/\/[^/]+\/api\/v1\/media\/tours\//.test(url)) {
    const own = url.replace(/^https?:\/\/[^/]+(?=\/api\/v1\/media\/tours\/)/, API_URL);
    return size ? `${own}?size=${size}` : own;
  }
  return /^https:\/\//.test(url) ? url : null;
}

/** La foto de perfil de alguien, a partir del nombre de archivo que guarda el backend. */
export const profilePhotoUrl = (photo) => (photo ? `${API_URL}/api/v1/media/tours/${photo}?size=mini` : null);

// --- Tokens de la sesión ---
// El token de acceso dura 15 minutos. El de renovación sirve para pedir otro sin volver a entrar. En la
// web no lo tenemos (refreshToken es null): va en una cookie que solo manejan el navegador y el backend.
const IS_WEB = Platform.OS === 'web';
let tokens = null; // { accessToken, refreshToken } o null si eres invitado
let refreshing = null; // renovación en marcha, para no lanzar dos a la vez
let onTokensChange = () => {};

export function setTokens(next) {
  tokens = next;
}

/** session.js se apunta aquí para guardar los tokens nuevos o cerrar la sesión si caducan. */
export function listenTokens(listener) {
  onTokensChange = listener;
}

/**
 * Cambia el token de renovación por una pareja nueva; el viejo deja de servir. Si varias peticiones
 * lo necesitan a la vez, todas esperan a la misma renovación.
 */
export function refreshTokens(refreshToken = tokens?.refreshToken) {
  refreshing ??= inTurn(() =>
    call('/api/v1/auth/refresh', { method: 'POST', body: IS_WEB ? undefined : { refreshToken } })
  )
    .then((next) => {
      tokens = { accessToken: next.accessToken, refreshToken: next.refreshToken };
      onTokensChange(tokens);
      return tokens;
    })
    .catch((err) => {
      // Un 4xx significa que el servidor ya no acepta la sesión. Si es un fallo de red, se conserva.
      if (err.status >= 400 && err.status < 500) {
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
async function readResponse(res) {
  if (res.status === 204) return null;

  const text = await res.text();
  let data = null;
  try {
    data = text ? JSON.parse(text) : null;
  } catch {
    // No era JSON: se trata como una respuesta vacía.
  }

  if (!res.ok) {
    const err = new Error(trError(data?.errorCode, data?.detail || data?.title));
    err.status = res.status;
    err.code = data?.errorCode || `HTTP_${res.status}`;
    err.violations = Array.isArray(data?.violations)
      ? data.violations.map((v) => ({ ...v, message: trField(v.message) }))
      : [];
    throw err;
  }
  return data;
}

/** Hace una petición con timeout. "credentials: include" envía la cookie de invitado en web. */
async function call(path, { method = 'GET', body, headers = {}, credentials = 'include', timeoutMs = 15000, signal } = {}) {
  const isForm = body instanceof FormData;
  const controller = !signal && typeof AbortController !== 'undefined' ? new AbortController() : null;
  const timer = controller && timeoutMs > 0 ? setTimeout(() => controller.abort(), timeoutMs) : null;
  let res;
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
      body: body === undefined || isForm ? body : JSON.stringify(body),
    });
  } catch (cause) {
    const timedOut = cause?.name === 'AbortError' && controller?.signal?.aborted;
    const err = new Error(
      timedOut
        ? tr('El servidor ha tardado demasiado en responder. Inténtalo de nuevo.')
        : tr('No hay conexión con Globalest. Comprueba que el backend está en marcha.')
    );
    err.code = timedOut ? 'TIMEOUT' : 'NETWORK';
    throw err;
  } finally {
    if (timer) clearTimeout(timer);
  }
  return readResponse(res);
}

/**
 * Como call(), pero demostrando quién eres. Si el token de acceso ha caducado (401), lo renueva y
 * repite la petición una vez. Si ya no se puede renovar, solo las lecturas GET siguen como invitado;
 * las mutaciones (POST/PUT/PATCH/DELETE) propagan el error de sesión.
 */
async function request(path, options = {}) {
  const method = (options.method ?? 'GET').toUpperCase();
  const retryAsGuest = options.retryAsGuest ?? method === 'GET';
  const send = () =>
    call(path, {
      ...options,
      headers: {
        ...options.headers,
        ...(tokens ? { Authorization: `Bearer ${tokens.accessToken}` } : {}),
      },
    });
  try {
    return await send();
  } catch (err) {
    if (err.status !== 401 || !tokens) throw err;
    await refreshTokens().catch((refreshErr) => {
      if (tokens || !retryAsGuest) throw refreshErr;
    });
    return send();
  }
}

/** Crea una clave única por cada intento de reserva. Si la misma clave llega dos veces, el backend
 * entiende que es el mismo intento y no reserva de nuevo. */
export function newIdempotencyKey() {
  return (
    globalThis.crypto?.randomUUID?.() ||
    `idem-${Date.now()}-${Math.random().toString(36).slice(2)}`
  );
}

/** Convierte { q: 'tapas', category: '' } en "?q=tapas": los campos vacíos no se envían. */
function query(params) {
  const filled = Object.entries(params).filter(([, v]) => v !== undefined && String(v).trim() !== '');
  return `?${new URLSearchParams(filled.map(([k, v]) => [k, String(v).trim()]))}`;
}

// --- Cuenta ---
export const registerUser = (payload) => call('/api/v1/users/register', { method: 'POST', body: payload });
export const loginUser = (identifier, password) =>
  call('/api/v1/auth/login', { method: 'POST', body: { identifier, password } });
export const logoutUser = (refreshToken) =>
  call('/api/v1/auth/logout', { method: 'POST', body: IS_WEB ? undefined : { refreshToken } });
export const getMe = () => request('/api/v1/users/me');
export const updateMe = (payload) => request('/api/v1/users/me', { method: 'PUT', body: payload });
/** Cierra todas las sesiones, también esta: después hay que volver a entrar con la nueva. */
export const changePassword = (currentPassword, newPassword) =>
  request('/api/v1/users/me/password', { method: 'PUT', body: { currentPassword, newPassword } });
export const uploadMyPhoto = (formData) => request('/api/v1/users/me/photo', { method: 'POST', body: formData });
export const removeMyPhoto = () => request('/api/v1/users/me/photo', { method: 'DELETE' });

// --- Tours ---
/**
 * Los tours de un recuadro del mapa, [latMin, lonMin, latMax, lonMax], de más a menos importante.
 * Devuelve { total, tours }: cada tour trae solo lo que cabe en un pin y en una tarjeta. Si "total" es
 * mayor que los que llegan, al acercarse saldrán más.
 */
export const getMapTours = ({ box: [minLat, minLon, maxLat, maxLon], q, category }) =>
  request(`/api/v1/tours/map${query({ minLat, minLon, maxLat, maxLon, limit: 300, q, category })}`);

const pathPart = (value) => encodeURIComponent(String(value));

export const getTour = (id) => request(`/api/v1/tours/${pathPart(id)}`);

/** La ficha sin enviar quién eres. Así, leer el nombre de un tour no lo apunta en tu historial. */
export const getTourQuietly = (id) => call(`/api/v1/tours/${pathPart(id)}`, { credentials: 'omit' });

export const getTourHistory = () => request('/api/v1/tours/history');
export const getMyTours = () => request('/api/v1/tours/mine');
export const createTour = (payload) => request('/api/v1/tours', { method: 'POST', body: payload });

/**
 * Busca un lugar por su nombre. Devuelve { name, lat, lon, radiusMeters }, o null si no existe. Solo se
 * llama al pulsar "Buscar", nunca mientras se escribe.
 */
export const findPlace = (text) =>
  call(`/api/v1/places${query({ q: text })}`).catch((err) => {
    if (err.code === 'PLACE_NOT_FOUND') return null;
    throw err;
  });

// --- Horarios y reseñas ---
export const getOccurrences = (tourId) => request(`/api/v1/tours/${pathPart(tourId)}/occurrences`);
export const addOccurrence = (tourId, payload) =>
  request(`/api/v1/tours/${pathPart(tourId)}/occurrences`, { method: 'POST', body: payload });
export const getReviews = (tourId) => request(`/api/v1/tours/${pathPart(tourId)}/reviews`);
export const createReview = (tourId, payload) =>
  request(`/api/v1/tours/${pathPart(tourId)}/reviews`, { method: 'POST', body: payload });

// --- Reservas ---
// La clave de idempotencia viaja en una cabecera, no dentro de los datos.
export const createBooking = (payload, idempotencyKey) =>
  request('/api/v1/bookings', {
    method: 'POST',
    body: payload,
    headers: { 'Idempotency-Key': idempotencyKey },
  });
export const getMyBookings = () => request('/api/v1/bookings/me');
export const cancelBooking = (id) => request(`/api/v1/bookings/${pathPart(id)}/cancel`, { method: 'POST' });

// --- Fotos ---
export const uploadImage = (formData) =>
  request('/api/v1/media/tours', { method: 'POST', body: formData });
