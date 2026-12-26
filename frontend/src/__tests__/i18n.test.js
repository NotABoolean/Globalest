import fs from 'fs';
import path from 'path';
import ca from '../i18n/ca';
import en from '../i18n/en';
import { pickLanguage, tr } from '../i18n';

const SRC = path.resolve('src');

/** Los textos que el código pasa a tr() y a plural(). */
function usedTexts() {
  const texts = new Set();
  for (const name of fs.readdirSync(SRC, { recursive: true })) {
    if (!name.endsWith('.js') || name.includes('__tests__')) continue;
    // Sin comentarios: dentro hay ejemplos.
    const code = fs.readFileSync(path.join(SRC, name), 'utf8').replace(/\/\*[\s\S]*?\*\/|^\s*\/\/.*$/gm, '');
    for (const [, text] of code.matchAll(/\btr\(\s*'([^']+)'/g)) texts.add(text);
    for (const [, one, many] of code.matchAll(/\bplural\([^')]*?'([^']+)'(?:, '([^']+)')?/g)) {
      texts.add(one);
      texts.add(many ?? `${one}s`);
    }
  }
  return [...texts];
}

const gaps = (text) => (text.match(/\{\w+\}/g) ?? []).sort();

test.each([
  ['inglés', en],
  ['catalán', ca],
])('todos los textos están en %s, con los mismos huecos', (_, words) => {
  const texts = usedTexts();
  expect(texts.length).toBeGreaterThan(250);
  expect(texts.filter((text) => !(text in words))).toEqual([]);
  expect(Object.keys(words).filter((text) => gaps(text).join() !== gaps(words[text]).join())).toEqual([]);
});

test('los dos idiomas traducen lo mismo', () => {
  expect(Object.keys(ca)).toEqual(Object.keys(en));
});

test('los días y los meses están completos', () => {
  for (const words of [en, ca]) {
    expect(words['dom lun mar mié jue vie sáb'].split(' ')).toHaveLength(7);
    expect(words['ene feb mar abr may jun jul ago sep oct nov dic'].split(' ')).toHaveLength(12);
  }
});

test('el idioma es el elegido, si no el del dispositivo y, si no lo hablamos, inglés', () => {
  expect(pickLanguage('ca', 'en-GB')).toBe('ca');
  expect(pickLanguage(null, 'ca-ES')).toBe('ca');
  expect(pickLanguage('klingon', 'es_MX')).toBe('es');
  expect(pickLanguage(null, 'fr-FR')).toBe('en');
  expect(pickLanguage(null, undefined)).toBe('es');
});

test('rellena los huecos y deja los que no conoce', () => {
  expect(tr('Hola, {name}.', { name: 'Ana' })).toBe('Hola, Ana.');
  expect(tr('Hola, {name}.')).toBe('Hola, {name}.');
});
