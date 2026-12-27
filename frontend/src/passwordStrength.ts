import { tr } from './i18n';

export type PasswordLevel = 'empty' | 'short' | 'guessable' | 'fair' | 'good' | 'strong';

// El mismo que Password.java: lo que pide el NIST (SP 800-63B-4) si la contraseña es la única protección.
const MIN_LENGTH = 15;

// Lo primero que prueba un atacante. Las largas van antes que las que llevan dentro.
// shortcut: no conoce el diccionario ni las contraseñas filtradas; si hace falta, zxcvbn (unos 400 KB, ya comprimida)
const COMMON = [
  'administrator', 'admin', 'contrasena', 'contrasenya', 'password', 'passwort', 'passw0rd', 'p@ssw0rd',
  'qwertyuiop', 'qwertyui', 'qwerty', 'asdfghjkl', 'asdfgh', 'zxcvbnm', 'iloveyou', 'letmein', 'welcome', 'sunshine',
  'princess', 'football', 'monkey', 'bienvenido', 'benvenuto', 'willkommen', 'usuario', 'secreto', 'clave', 'globalest',
];

/** "Fernández" -> "fernandez": casi nadie pone tildes en una contraseña. */
const plain = (text: string): string => text.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '').normalize('NFC');

/**
 * Cuántas letras hay que adivinar de verdad. Una palabra muy usada o un dato tuyo cuentan como una, igual que "aaaa".
 * En las series, como "1234" o "dcba", solo cuentan las dos primeras, y un trozo repetido cuenta una vez.
 */
function guessableLength(password: string, personal: readonly string[]): number {
  const mine = personal.flatMap((text) => plain(text).split(/[^\p{L}\p{N}]+/u)).filter((word) => word.length > 3);
  let text = plain(password);
  for (const word of [...COMMON, ...mine.sort((a, b) => b.length - a.length)]) text = text.split(word).join('\0');
  text = text.replace(/(.{3,}?)\1+/g, '$1');

  let count = 0;
  let lastStep = NaN;
  for (let i = 0; i < text.length; i++) {
    const step = i ? text.charCodeAt(i) - text.charCodeAt(i - 1) : NaN;
    if (step !== 0 && (Math.abs(step) > 1 || step !== lastStep)) count++;
    lastStep = step;
  }
  return count;
}

/**
 * Lo buena que es una contraseña nueva y cuánto llena la barra, de 0 a 1. Cuenta la longitud y no si mezcla
 * mayúsculas o símbolos: es lo que recomienda el NIST. "personal" son los datos de la cuenta, que no deben ir dentro.
 */
export function passwordStrength(password: string, personal: readonly string[] = []): { level: PasswordLevel; fill: number } {
  if (!password) return { level: 'empty', fill: 0 };
  const length = guessableLength(password, personal);
  const fill = Math.min(1, length / MIN_LENGTH);
  if (password.length < MIN_LENGTH) return { level: 'short', fill };
  if (length < 8) return { level: 'guessable', fill };
  if (length < 12) return { level: 'fair', fill };
  return { level: length < MIN_LENGTH ? 'good' : 'strong', fill };
}

export function strengthText(level: PasswordLevel): string {
  switch (level) {
    case 'empty':
      return tr('Al menos 15 caracteres.');
    case 'short':
      return tr('Usa al menos 15 caracteres.');
    case 'guessable':
      return tr('Fácil de adivinar: evita tus datos y las palabras más usadas.');
    case 'fair':
      return tr('Justa. Añade otra palabra y será buena.');
    case 'good':
      return tr('Buena.');
    case 'strong':
      return tr('Muy buena.');
  }
}

/** Por qué no se puede usar esta contraseña, o undefined si vale. */
export function passwordProblem(password: string, personal?: readonly string[]): string | undefined {
  const { level } = passwordStrength(password, personal);
  return level === 'short' || level === 'guessable' ? strengthText(level) : undefined;
}
