import type { TourOccurrence } from '../api';
import { dateParts } from '../format';

const DAY_MS = 24 * 60 * 60 * 1000;

/**
 * Las salidas que aún no han empezado, por orden. Se compara "startsAt", el momento exacto, y no la
 * fecha escrita: así funciona aunque el tour sea en otro país.
 */
export function upcoming<T extends { startsAt: string }>(departures: readonly T[], now = Date.now()): T[] {
  return departures
    .filter((d) => Date.parse(d.startsAt) > now)
    .sort((a, b) => Date.parse(a.startsAt) - Date.parse(b.startsAt));
}

/** El mismo plazo que aplica el backend: se puede cancelar hasta 24 horas antes. */
export const canStillCancel = (departure: { startsAt: string }, now = Date.now()): boolean =>
  Date.parse(departure.startsAt) - now >= DAY_MS;

/**
 * La regla del backend para quien organiza: a menos de 7 días, y con plazas reservadas, solo se cancela por
 * causa mayor.
 */
export const needsForceMajeure = (
  { startsAt, capacity, availableSeats }: Pick<TourOccurrence, 'startsAt' | 'capacity' | 'availableSeats'>,
  now = Date.now(),
): boolean => availableSeats < capacity && Date.parse(startsAt) - now < 7 * DAY_MS;

/** "mar 22 dic". */
export function dayText({ date }: { date: string }): string {
  const { weekday, day, month } = dateParts(date);
  return `${weekday} ${day} ${month}`;
}

/** "10:00 – 12:00". */
export const hoursText = ({ startTime, endTime }: { startTime: string; endTime: string }): string =>
  `${startTime.slice(0, 5)} – ${endTime.slice(0, 5)}`;

/** Si el tour está en otra zona horaria, conviene avisar de que las horas son las de allí. */
export const isOtherZone = ({ timeZone }: { timeZone: string }): boolean =>
  timeZone !== Intl.DateTimeFormat().resolvedOptions().timeZone;
