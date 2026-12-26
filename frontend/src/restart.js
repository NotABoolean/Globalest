import { reloadAppAsync } from 'expo';
import { Platform } from 'react-native';
import { readPref, writePref } from './prefs';

/**
 * Guarda una preferencia y vuelve a abrir la aplicación. El tema y el idioma se leen una sola vez, al
 * arrancar: así ninguna pantalla tiene que estar pendiente de que cambien.
 */
export async function savePrefAndRestart(name, value) {
  writePref(name, value);
  if (Platform.OS === 'web') {
    window.location.reload(); // el navegador se queda en la misma página
    return;
  }
  writePref('volver', 'ajustes');
  await reloadAppAsync();
}

/** En el móvil, al volver a abrirse, se regresa a los ajustes, que es donde estabas. */
export function cameFromSettings() {
  if (Platform.OS === 'web' || readPref('volver') !== 'ajustes') return false;
  writePref('volver', null);
  return true;
}
