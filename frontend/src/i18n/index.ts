import { useSyncExternalStore } from 'react';
import { I18nManager, Platform, Settings } from 'react-native';
import { readPref } from '../prefs';
import ca from './ca';
import de from './de';
import en from './en';
import it from './it';

export type LanguageId = 'es' | 'ca' | 'en' | 'it' | 'de';
export type LanguageOption = { id: LanguageId; label: string; locale: string };

/**
 * El idioma de la aplicación. En el código, los textos se escriben en español dentro de tr(): el propio
 * texto es la clave para buscar su traducción en el archivo de cada idioma. Si falta una, se ve en español.
 *
 * El idioma puede cambiar con la aplicación abierta (ver changeLanguage en ThemeFade.tsx). Por eso tr() se llama
 * al dibujar: en una constante de fuera de los componentes, el texto se quedaría en el idioma de antes.
 *
 * Solo cambia lo que dice la aplicación. Lo que escribe cada persona en su tour se queda como está.
 */
export const LANGUAGES: readonly LanguageOption[] = [
  { id: 'es', label: 'Español', locale: 'es-ES' },
  { id: 'ca', label: 'Català', locale: 'ca-ES' },
  { id: 'en', label: 'English', locale: 'en-GB' },
  { id: 'it', label: 'Italiano', locale: 'it-IT' },
  { id: 'de', label: 'Deutsch', locale: 'de-DE' },
];
const DICTIONARIES: Partial<Record<LanguageId, Record<string, string>>> = { ca, en, it, de };
const isLanguageId = (id: unknown): id is LanguageId => LANGUAGES.some((l) => l.id === id);

function deviceLanguage(): string | null | undefined {
  try {
    if (Platform.OS === 'web') return navigator.language;
    if (Platform.OS === 'ios') return Settings.get('AppleLanguages')?.[0];
    return I18nManager.getConstants().localeIdentifier;
  } catch {
    return null; // sin dispositivo al que preguntar, como en las pruebas: español
  }
}

/** El que se ha elegido en los ajustes o, si no, el del dispositivo. A quien habla otro, en inglés. */
export function pickLanguage(chosen: string | null | undefined, device?: string | null): LanguageId {
  if (isLanguageId(chosen)) return chosen;
  const own = String(device || 'es').slice(0, 2).toLowerCase();
  return isLanguageId(own) ? own : 'en';
}

export let lang: LanguageId = 'es';
export let locale = 'es-ES';
let words: Record<string, string> = {};
const listeners = new Set<() => void>();

/** Pone un idioma. Quien lo lee con useLanguage() se vuelve a dibujar. */
export function setLanguage(next: LanguageId): void {
  lang = next;
  locale = (LANGUAGES.find((l) => l.id === lang) ?? LANGUAGES[0]).locale;
  words = DICTIONARIES[lang] ?? {};
  if (Platform.OS === 'web' && typeof document !== 'undefined') document.documentElement.lang = lang;
  listeners.forEach((listener) => listener());
}
setLanguage(pickLanguage(readPref('idioma'), deviceLanguage()));

function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}
export const useLanguage = (): LanguageId => useSyncExternalStore(subscribe, () => lang);

/** tr('Hola, {name}.', { name: 'Ana' }) -> "Hi, Ana." */
export function tr(text: string, values: Record<string, string | number | null | undefined> = {}): string {
  return (words[text] ?? text).replace(/\{(\w+)\}/g, (gap, key) => String(values[key] ?? gap));
}

/**
 * El backend escribe sus errores en español. En otro idioma se traducen por su código, que no cambia aunque
 * se retoque el texto.
 */
export function trError(code?: string | null, detail?: string | null): string {
  if (lang === 'es') return detail || tr('Algo ha fallado en el servidor. Inténtalo otra vez.');
  return (code ? words[code] : undefined) ?? tr('Algo ha fallado en el servidor. Inténtalo otra vez.');
}

/** Lo mismo con el aviso de un campo mal rellenado. */
export function trField(message: string): string {
  return lang === 'es' ? message : words[message] ?? tr('Revisa este campo.');
}
