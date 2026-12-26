// En la web, el token de renovación va en una cookie HttpOnly que esta página no puede leer. Aquí solo
// se apunta quién ha entrado, con respaldo en memoria si el navegador bloquea localStorage (modo privado).
const KEY = 'globalest.session';
let memoryMark = null;

export const loadToken = async () => {
  try {
    return window.localStorage.getItem(KEY) ?? memoryMark;
  } catch {
    return memoryMark;
  }
};

export const saveToken = async (mark) => {
  memoryMark = mark || null;
  try {
    if (mark) window.localStorage.setItem(KEY, mark);
    else window.localStorage.removeItem(KEY);
  } catch {
    // Almacenamiento bloqueado por privacidad: mantenemos solo la marca en memoria de esta pestaña.
  }
};

/** La sesión es la misma en todas las pestañas. Avisa si en otra se ha entrado o salido. */
export function onSessionChangeElsewhere(listener) {
  const check = (event) => event.key === KEY && listener();
  window.addEventListener('storage', check);
  return () => window.removeEventListener('storage', check);
}

/**
 * El token de la cookie sirve una sola vez. Si dos pestañas lo renovasen a la vez, la segunda fallaría:
 * "locks" hace que esperen turno.
 */
export const inTurn = (task) =>
  typeof navigator !== 'undefined' && navigator.locks
    ? navigator.locks.request('globalest.refresh', task)
    : task();
