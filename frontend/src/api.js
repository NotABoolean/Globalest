export const API_URL = process.env.EXPO_PUBLIC_API_URL || 'http://localhost:8080';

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

export function newIdempotencyKey() {
  return (
    globalThis.crypto?.randomUUID?.() ||
    `idem-${Date.now()}-${Math.random().toString(36).slice(2)}`
  );
}

export function registerUser(payload) {
  return request('/api/v1/users/register', { method: 'POST', body: payload });
}

export function loginUser(email, password) {
  return request('/api/v1/auth/login', {
    method: 'POST',
    body: { email, password },
  });
}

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

export function getNearbyTours({ lat, lon, radiusMeters = 10000, category, token } = {}) {
  const params = new URLSearchParams({
    lat: String(lat),
    lon: String(lon),
    radiusMeters: String(radiusMeters),
  });
  if (category && category.trim()) {
    params.set('category', category.trim());
  }
  return request(`/api/v1/tours/nearby?${params.toString()}`, { token });
}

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
