// Este archivo reúne todas las llamadas al backend. Las pantallas no hacen fetch por su cuenta: usan
// estas funciones. API_URL es la dirección del backend; si no se configura otra, la de tu ordenador.
export const API_URL = process.env.EXPO_PUBLIC_API_URL || 'http://localhost:8080';

/**
 * Lee la respuesta del backend. Si todo fue bien devuelve los datos. Si hubo un error, lanza un Error
 * con el código (code), el texto (detail) y los campos incorrectos (violations) para poder enseñarlos.
 */
async function parseResponseBody(res) {
  if (res.status === 204) {
    return null;
  }

  const text = await res.text();
  let data = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = null;
    }
  }

  if (!res.ok) {
    const err = new Error(data?.detail || data?.title || 'Error en la petición');
    err.status = res.status;
    err.code = data?.errorCode || `HTTP_${res.status}`;
    err.detail = data?.detail || data?.title || 'Error en la petición';
    err.violations = Array.isArray(data?.violations) ? data.violations : [];
    throw err;
  }

  return data;
}

/**
 * Hace una petición al backend. Todas las funciones de abajo pasan por aquí, salvo la subida de
 * imágenes. "credentials: include" envía la cookie de invitado, y el token, si lo hay, demuestra quién
 * eres.
 */
async function request(path, { method = 'GET', body, token, headers = {} } = {}) {
  const res = await fetch(`${API_URL}${path}`, {
    method,
    credentials: 'include',
    headers: {
      ...(body !== undefined ? { 'Content-Type': 'application/json' } : {}),
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...headers,
    },
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });
  return parseResponseBody(res);
}

/**
 * Crea una clave única por cada intento de reserva. Si la misma clave llega dos veces, el backend
 * entiende que es el mismo intento y no reserva de nuevo.
 */
export function newIdempotencyKey() {
  return (
    globalThis.crypto?.randomUUID?.() ||
    `idem-${Date.now()}-${Math.random().toString(36).slice(2)}`
  );
}

// --- Cuenta y sesión ---
export function registerUser(payload) {
  return request('/api/v1/users/register', { method: 'POST', body: payload });
}

export function loginUser(identifier, password) {
  return request('/api/v1/auth/login', {
    method: 'POST',
    body: { identifier, password },
  });
}

// Cambia el refresh token por una pareja de tokens nueva. El viejo deja de servir.
export function refreshTokens(refreshToken) {
  return request('/api/v1/auth/refresh', {
    method: 'POST',
    body: { refreshToken },
  });
}

export function logoutUser(refreshToken) {
  return request('/api/v1/auth/logout', {
    method: 'POST',
    body: { refreshToken },
  });
}

export function getMe(token) {
  return request('/api/v1/users/me', { token });
}

/**
 * Busca tours alrededor de un punto. Solo añade el texto y la categoría si se han escrito.
 */
export function getNearbyTours({ lat, lon, radiusMeters = 10000, category, q, token } = {}) {
  const params = new URLSearchParams({
    lat: String(lat),
    lon: String(lon),
    radiusMeters: String(radiusMeters),
  });
  if (q && q.trim()) {
    params.set('q', q.trim());
  }
  if (category && category.trim()) {
    params.set('category', category.trim());
  }
  return request(`/api/v1/tours/nearby?${params.toString()}`, { token });
}

/**
 * Busca tours en todo el mundo por texto, categoría o autor.
 */
export function searchToursGlobal({ q, category, author, limit = 20, token } = {}) {
  const params = new URLSearchParams({ limit: String(limit) });
  if (q && q.trim()) {
    params.set('q', q.trim());
  }
  if (category && category.trim()) {
    params.set('category', category.trim());
  }
  if (author && author.trim()) {
    params.set('author', author.trim());
  }
  return request(`/api/v1/tours/search?${params.toString()}`, { token });
}

/**
 * Sube una foto. Comprueba antes el tipo y el tamaño para avisar rápido, pero la revisión que cuenta
 * es la del servidor. No usa request() porque un archivo se envía como formulario y no como JSON.
 */
export async function uploadTourImage(file, token) {
  const allowedTypes = ['image/png', 'image/jpeg', 'image/webp'];
  if (!file || !allowedTypes.includes(file.type)) {
    const err = new Error('Solo se permiten imágenes PNG, JPEG o WebP.');
    err.code = 'INVALID_FILE_TYPE';
    err.detail = 'Solo se permiten imágenes PNG, JPEG o WebP.';
    throw err;
  }
  if (file.size <= 0 || file.size > 5 * 1024 * 1024) {
    const err = new Error('La imagen no puede superar los 5 MB.');
    err.code = 'FILE_TOO_LARGE';
    err.detail = 'La imagen no puede superar los 5 MB.';
    throw err;
  }

  const formData = new FormData();
  formData.append('file', file);

  const res = await fetch(`${API_URL}/api/v1/media/tours`, {
    method: 'POST',
    credentials: 'include',
    headers: token ? { Authorization: `Bearer ${token}` } : {},
    body: formData,
  });
  return parseResponseBody(res);
}

// --- Tours, horarios y reseñas ---
export function getTourDetail(id, token) {
  return request(`/api/v1/tours/${id}`, { token });
}

export function getTourHistory(token) {
  return request('/api/v1/tours/history', { token });
}

export function getMyTours(token) {
  return request('/api/v1/tours/mine', { token });
}

export function createTour(payload, token) {
  return request('/api/v1/tours', { method: 'POST', body: payload, token });
}

export function getOccurrences(tourId) {
  return request(`/api/v1/tours/${tourId}/occurrences`);
}

export function addOccurrence(tourId, payload, token) {
  return request(`/api/v1/tours/${tourId}/occurrences`, {
    method: 'POST',
    body: payload,
    token,
  });
}

export function getReviews(tourId) {
  return request(`/api/v1/tours/${tourId}/reviews`);
}

export function createReview(tourId, payload, token) {
  return request(`/api/v1/tours/${tourId}/reviews`, {
    method: 'POST',
    body: payload,
    token,
  });
}

// --- Reservas ---
// La clave de idempotencia viaja en una cabecera, no dentro de los datos.
export function createBooking(payload, idempotencyKey, token) {
  return request('/api/v1/bookings', {
    method: 'POST',
    body: payload,
    token,
    headers: idempotencyKey ? { 'Idempotency-Key': idempotencyKey } : {},
  });
}

export function getMyBookings(token) {
  return request('/api/v1/bookings/me', { token });
}

export function cancelBooking(id, token) {
  return request(`/api/v1/bookings/${id}/cancel`, { method: 'POST', token });
}
