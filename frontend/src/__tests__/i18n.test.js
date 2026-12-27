import { parseSync, traverse } from '@babel/core';
import fs from 'fs';
import path from 'path';
import ca from '../i18n/ca';
import en from '../i18n/en';
import { dateParts, formatPrice } from '../format';
import { lang, locale, pickLanguage, setLanguage, tr, trError, trField } from '../i18n';

const SRC = path.resolve('src');

/** Los textos que el código pasa a tr() y a plural(). */
function usedTexts() {
  const texts = new Set();
  for (const name of fs.readdirSync(SRC, { recursive: true })) {
    if (!/\.(js|tsx?)$/.test(name) || name.endsWith('.d.ts') || name.includes('__tests__')) continue;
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

test('el idioma cambia con la aplicación abierta, también en las fechas y los precios', () => {
  const before = lang;
  try {
    setLanguage('en');
    expect([lang, locale, tr('Gratis'), formatPrice(25.5), dateParts('2026-12-22').month]).toEqual(['en', 'en-GB', 'Free', '€25.50', 'Dec']);
    setLanguage('es');
    expect([lang, locale, tr('Gratis'), formatPrice(25.5), dateParts('2026-12-22').month]).toEqual(['es', 'es-ES', 'Gratis', '25,50 €', 'dic']);
  } finally {
    setLanguage(before);
  }
});

test('ningún texto se traduce al cargar el archivo: no cambiaría con el idioma', () => {
  const early = [];
  for (const name of fs.readdirSync(SRC, { recursive: true })) {
    if (!/\.(js|tsx?)$/.test(name) || name.endsWith('.d.ts') || name.includes('__tests__')) continue;
    const ast = parseSync(fs.readFileSync(path.join(SRC, name), 'utf8'), { filename: name, presets: ['babel-preset-expo'] });
    traverse(ast, {
      Function: (inner) => inner.skip(),
      CallExpression: ({ node }) => {
        if (node.callee.name === 'tr') early.push(`${name}:${node.loc.start.line}`);
      },
    });
  }
  expect(early).toEqual([]);
});

test('trError y trField priorizan el texto del backend en español y traducen o usan genérico fuera de español', () => {
  const before = lang;
  const emailMsg = 'El formato del correo electrónico no es válido.';
  try {
    setLanguage('es');
    expect(trError('INVALID_CREDENTIALS', 'Detalle propio')).toBe('Detalle propio');
    expect(trError('INVALID_CREDENTIALS', '')).toBe('Algo ha fallado en el servidor. Inténtalo otra vez.');
    expect(trField('Texto del backend')).toBe('Texto del backend');

    setLanguage('en');
    expect(trError('INVALID_CREDENTIALS', 'Detalle propio')).toBe('Wrong username or password.');
    expect(trError('CODIGO_DESCONOCIDO', 'Detalle propio')).toBe('Something went wrong on the server. Try again.');
    expect(trField(emailMsg)).toBe('That email does not look right.');
    expect(trField('Aviso desconocido')).toBe('Check this field.');

    setLanguage('ca');
    expect(trError('INVALID_CREDENTIALS', 'Detalle propio')).toBe('Usuari o contrasenya incorrectes.');
    expect(trError('CODIGO_DESCONOCIDO', 'Detalle propio')).toBe('Alguna cosa ha fallat al servidor. Torna-ho a provar.');
    expect(trField(emailMsg)).toBe('El format del correu electrònic no és vàlid.');
    expect(trField('Aviso desconocido')).toBe('Revisa aquest camp.');
  } finally {
    setLanguage(before);
  }
});
