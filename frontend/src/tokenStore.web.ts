// En la web, el token de renovación va en una cookie HttpOnly que esta página no puede leer. Aquí solo
// se apunta quién ha entrado, con respaldo en memoria si el navegador bloquea localStorage (modo privado).
const KEY = 'globalest.session';
let memoryMark: string | null = null;

export const loadToken = async (): Promise<string | null> => {
  try {
    return window.localStorage.getItem(KEY);
  } catch {
    return memoryMark;
  }
};

export const saveToken = async (mark: string | null | undefined): Promise<void> => {
  memoryMark = mark || null;
  try {
    if (mark) window.localStorage.setItem(KEY, mark);
    else window.localStorage.removeItem(KEY);
  } catch {
    // Almacenamiento bloqueado por privacidad: mantenemos solo la marca en memoria de esta pestaña.
  }
};

/** La sesión es la misma en todas las pestañas. Avisa si en otra se ha entrado o salido. */
export function onSessionChangeElsewhere(listener: () => void): () => void {
  const check = (event: StorageEvent) => event.key === KEY && listener();
  window.addEventListener('storage', check);
  return () => window.removeEventListener('storage', check);
}

/**
 * El token de la cookie sirve una sola vez. Si dos pestañas lo renovasen a la vez, la segunda fallaría:
 * "locks" hace que esperen turno.
 */
export const inTurn = <T>(task: () => Promise<T>): Promise<T> =>
  typeof navigator !== 'undefined' && navigator.locks
    ? navigator.locks.request('globalest.refresh', task)
    : task();
