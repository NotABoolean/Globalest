import { lang, tr } from './i18n';

// Funciones para escribir datos de forma legible. No dependen de ninguna pantalla.

/** 4.5 -> "4,5", y en inglés "4.5". */
export function formatDecimal(number, digits) {
  const text = number.toFixed(digits);
  return lang === 'en' ? text : text.replace('.', ',');
}

/** 25 -> "25 €", 25.5 -> "25,50 €", 0 -> "Gratis". En inglés el símbolo va delante: "€25". */
export function formatPrice(value) {
  const number = Number(value) || 0;
  if (number === 0) return tr('Gratis');
  const text = Number.isInteger(number) ? String(number) : formatDecimal(number, 2);
  return lang === 'en' ? `€${text}` : `${text} €`;
}

/** 150 -> "2 h 30 min". */
export function formatMinutes(total) {
  const minutes = Math.max(1, Math.round(Number(total) || 0));
  const hours = Math.floor(minutes / 60);
  return [hours && `${hours} h`, minutes % 60 && `${minutes % 60} min`].filter(Boolean).join(' ');
}

/** 850 -> "850 m", 1800 -> "1,8 km". */
export function formatDistance(meters) {
  if (meters < 1000) return `${Math.round(meters)} m`;
  const km = meters / 1000;
  return `${km < 10 ? formatDecimal(km, 1) : Math.round(km)} km`;
}

/** plural(1, 'parada') -> "1 parada", plural(3, 'parada') -> "3 paradas". Las dos formas se traducen. */
export function plural(count, word, many = `${word}s`) {
  return `${count} ${tr(count === 1 ? word : many)}`;
}

/**
 * Convierte lo que escribe una persona en un número. Acepta la coma decimal: "25,50" -> 25.5.
 * Devuelve null si no es un número.
 */
export function parseNumber(text) {
  const clean = String(text).trim().replace(',', '.');
  if (!/^\d+(\.\d+)?$/.test(clean)) return null;
  return Number(clean);
}

const DAYS = tr('dom lun mar mié jue vie sáb').split(' ');
const MONTHS = tr('ene feb mar abr may jun jul ago sep oct nov dic').split(' ');
const pad = (n) => String(n).padStart(2, '0');

/** Fecha en el formato del backend, "2026-12-22", con el día de aquí y no el de Londres. */
export function toIsoDate(date) {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`;
}

/** "2026-12-22" -> { weekday: 'mar', day: 22, month: 'dic' }. */
export function dateParts(iso) {
  const [year, month, day] = iso.split('-').map(Number);
  const date = new Date(year, month - 1, day);
  return { weekday: DAYS[date.getDay()], day, month: MONTHS[month - 1] };
}

/** Minutos desde medianoche -> "10:30". */
export function toClock(minutes) {
  return `${pad(Math.floor(minutes / 60))}:${pad(minutes % 60)}`;
}

/** "gastronomia" -> "Gastronomia". */
export const capitalize = (text) => text.charAt(0).toUpperCase() + text.slice(1);

/** Una categoría para enseñarla: las conocidas se traducen y las que inventa cada autor se dejan igual. */
export const categoryName = (name) => capitalize(tr(name));
