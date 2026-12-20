import { newIdempotencyKey } from '../api';

/**
 * Un intento de reserva y su clave. Mientras pidas lo mismo, la clave no cambia: si la conexión se
 * corta y vuelves a pulsar, el backend sabe que no es otra reserva. Si cambias algo, la clave es nueva.
 */
export function createBookingAttempt() {
  let current = null; // { details, key }
  return {
    keyFor(request) {
      const details = JSON.stringify(request);
      if (current?.details !== details) current = { details, key: newIdempotencyKey() };
      return current.key;
    },
    /** El intento ha terminado, bien o mal. El siguiente será otro distinto. */
    finish() {
      current = null;
    },
  };
}
