import { newIdempotencyKey } from '../api';

/**
 * Un intento de reserva y su clave. Mientras pidas lo mismo, la clave no cambia: si la conexión se
 * corta y vuelves a pulsar, el backend sabe que no es otra reserva. Si cambias algo, la clave es nueva.
 */
export function createBookingAttempt() {
  let current: { details: string; key: string } | null = null;
  return {
    keyFor(request: unknown): string {
      const details = JSON.stringify(request);
      if (current?.details !== details) current = { details, key: newIdempotencyKey() };
      return current.key;
    },
    /** El intento ha terminado, bien o mal. El siguiente será otro distinto. */
    finish(): void {
      current = null;
    },
  };
}
