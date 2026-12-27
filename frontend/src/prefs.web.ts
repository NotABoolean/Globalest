// En la web, las preferencias van en localStorage. "public/index.html" lee el tema del mismo sitio.
export function readPref(name: string): string | null {
  try {
    return window.localStorage.getItem(`globalest.${name}`);
  } catch {
    return null; // almacenamiento bloqueado por privacidad
  }
}

export function writePref(name: string, value: string | null): void {
  try {
    if (value) window.localStorage.setItem(`globalest.${name}`, value);
    else window.localStorage.removeItem(`globalest.${name}`);
  } catch {
    // Almacenamiento bloqueado: la elección no se puede recordar.
  }
}
