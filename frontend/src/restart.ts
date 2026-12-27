import { reloadAppAsync } from 'expo';
import { Platform } from 'react-native';
import { readPref, writePref } from './prefs';

/** Vuelve a abrir la aplicación en los ajustes. Solo hace falta en Android al cambiar de tema: ver theme.ts. */
export async function restartIntoSettings(): Promise<void> {
  writePref('volver', 'ajustes');
  await reloadAppAsync();
}

/** En el móvil, al volver a abrirse, se regresa a los ajustes, que es donde estabas. */
export function cameFromSettings(): boolean {
  if (Platform.OS === 'web' || readPref('volver') !== 'ajustes') return false;
  writePref('volver', null);
  return true;
}
