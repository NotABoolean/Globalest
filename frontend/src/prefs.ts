import * as SecureStore from 'expo-secure-store';

/**
 * Lo que elige la persona en este dispositivo: el tema y el idioma. Se lee al momento, sin esperar, porque
 * hace falta antes de dibujar la primera pantalla.
 *
 * No es un secreto, pero así se aprovecha el almacén que ya usa la sesión y no hace falta otra librería.
 */
export function readPref(name: string): string | null {
  try {
    return SecureStore.getItem(`globalest.${name}`);
  } catch {
    return null; // sin preferencia guardada se usa la del móvil
  }
}

/** Con "null" se borra y vuelve a mandar lo que diga el móvil. */
export function writePref(name: string, value: string | null): void {
  if (value) SecureStore.setItem(`globalest.${name}`, value);
  else SecureStore.deleteItemAsync(`globalest.${name}`).catch(() => {});
}
