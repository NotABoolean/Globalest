// En la web, el token de renovación va en una cookie que pone el backend y que esta página no puede
// leer. Aquí solo se apunta quién ha entrado, para saber si merece la pena intentar recuperar la sesión.
const KEY = 'globalest.session';

export const loadToken = async () => window.localStorage.getItem(KEY);
export const saveToken = async (mark) => {
  if (mark) window.localStorage.setItem(KEY, mark);
  else window.localStorage.removeItem(KEY);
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
  navigator.locks ? navigator.locks.request('globalest.refresh', task) : task();
