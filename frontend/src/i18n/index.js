import { I18nManager, Platform, Settings } from 'react-native';
import { readPref } from '../prefs';
import ca from './ca';
import en from './en';

/**
 * El idioma de la aplicación. En el código, los textos se escriben en español dentro de tr(): el propio
 * texto es la clave para buscar su traducción en ca.js y en.js. Si falta una, se ve en español.
 *
 * Solo cambia lo que dice la aplicación. Lo que escribe cada persona en su tour se queda como está.
 */
export const LANGUAGES = [
  { id: 'es', label: 'Español', locale: 'es-ES' },
  { id: 'ca', label: 'Català', locale: 'ca-ES' },
  { id: 'en', label: 'English', locale: 'en-GB' },
];
const DICTIONARIES = { ca, en };

function deviceLanguage() {
  try {
    if (Platform.OS === 'web') return navigator.language;
    if (Platform.OS === 'ios') return Settings.get('AppleLanguages')?.[0];
    return I18nManager.getConstants().localeIdentifier;
  } catch {
    return null; // sin dispositivo al que preguntar, como en las pruebas: español
  }
}

/** El que se ha elegido en los ajustes o, si no, el del dispositivo. A quien habla otro, en inglés. */
export function pickLanguage(chosen, device) {
  const known = (id) => LANGUAGES.some((l) => l.id === id);
  if (known(chosen)) return chosen;
  const own = String(device || 'es').slice(0, 2).toLowerCase();
  return known(own) ? own : 'en';
}

// Se decide una vez, al abrir. Cambiarlo en los ajustes vuelve a abrir la aplicación.
export const lang = pickLanguage(readPref('idioma'), deviceLanguage());
export const { locale } = LANGUAGES.find((l) => l.id === lang);
const words = DICTIONARIES[lang] ?? {};

/** tr('Hola, {name}.', { name: 'Ana' }) -> "Hi, Ana." */
export function tr(text, values = {}) {
  return (words[text] ?? text).replace(/\{(\w+)\}/g, (gap, key) => values[key] ?? gap);
}

/**
 * El backend escribe sus errores en español. En otro idioma se traducen por su código, que no cambia aunque
 * se retoque el texto.
 */
export function trError(code, detail) {
  if (lang === 'es') return detail || tr('Algo ha fallado en el servidor. Inténtalo otra vez.');
  return words[code] ?? tr('Algo ha fallado en el servidor. Inténtalo otra vez.');
}

/** Lo mismo con el aviso de un campo mal rellenado. */
export function trField(message) {
  return lang === 'es' ? message : words[message] ?? tr('Revisa este campo.');
}

if (Platform.OS === 'web' && typeof document !== 'undefined') document.documentElement.lang = lang;
