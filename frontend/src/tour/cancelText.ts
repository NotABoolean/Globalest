import type { Booking } from '../api';
import { tr } from '../i18n';

/** El motivo de causa mayor, o null si esta versión no lo conoce. */
export function categoryText(category: string | null | undefined): string | null {
  switch (category) {
    case 'WEATHER': return tr('Mal tiempo');
    case 'SAFETY': return tr('Seguridad');
    case 'AUTHORITY': return tr('Orden de una autoridad');
    case 'PERSONAL': return tr('Imprevisto personal');
    case 'OTHER': return tr('Otro motivo');
    default: return null;
  }
}

/**
 * Por qué se canceló una reserva, o null si no hay nada que explicar. No dice si el autor retiró el tour o cerró
 * su cuenta: el servidor tampoco lo cuenta.
 */
export function cancelText(
  booking: Pick<Booking, 'status' | 'tourRemoved' | 'cancelReason' | 'cancelCategory'>,
): string | null {
  const gone = booking.tourRemoved ? tr('Este tour ya no está disponible.') : null;
  if (booking.status === 'CONFIRMED') return gone;
  switch (booking.cancelReason) {
    case 'TRAVELER_CANCELLED': return tr('La cancelaste tú.');
    case 'DEPARTURE_CANCELLED': return tr('Quien lo organiza canceló esta salida.');
    case 'TOUR_UNAVAILABLE': return tr('Este tour ya no está disponible.');
    case 'FORCE_MAJEURE': {
      // «Otro motivo» no explica nada: el detalle está en la nota, que es interna.
      const reason = booking.cancelCategory === 'OTHER' ? null : categoryText(booking.cancelCategory);
      return reason ? tr('Se canceló por causa mayor. Motivo: {reason}.', { reason }) : tr('Se canceló por causa mayor.');
    }
    case null:
    case undefined: return gone; // antigua: no se guardó el motivo
    default: return tr('Esta salida se canceló.');
  }
}
