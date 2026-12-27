import fs from 'fs';
import { passwordProblem, passwordStrength } from '../passwordStrength';

const level = (password, personal) => passwordStrength(password, personal).level;

test('lo que rechaza el servidor por ser muy común, aquí también sale como fácil de adivinar, aunque se repita', () => {
  const java = fs.readFileSync('../backend/src/main/java/com/sebas/globalest/user/domain/model/CommonPasswordBlocklist.java', 'utf8');
  const blocked = [...java.match(/Stream\.of\(([\s\S]*?)\)\.sorted/)[1].matchAll(/"([^"]+)"/g)].map(([, word]) => word);
  expect(blocked.length).toBeGreaterThan(30);
  const long = blocked.map((word) => word.repeat(Math.ceil(15 / word.length)));
  expect(long.filter((word) => level(word) !== 'guessable')).toEqual([]);
});

test('cuenta la longitud, no los símbolos: una frase gana a una palabra rara', () => {
  expect(level('')).toBe('empty');
  expect(level('Xk#9$zQ2')).toBe('short');
  expect(level('el gato negro')).toBe('short');
  expect(level('password el gato')).toBe('fair');
  expect(level('gato negro 12345')).toBe('good');
  expect(level('el gato negro salta')).toBe('strong');
  expect(level('🐈 en el tejado rojo')).toBe('strong');
});

test('las repeticiones, las series y las palabras muy usadas casi no suman', () => {
  for (const weak of ['aaaaaaaaaaaaaaaa', 'abcdefghijklmnop', '987654321098765', '1111222233334444', 'Globalest2026!!!!', 'Password1234567', 'holaholaholahola']) {
    expect([weak, level(weak)]).toEqual([weak, 'guessable']);
  }
});

test('los datos de la cuenta no cuentan, vengan como vengan', () => {
  const personal = ['lucia_viajera', 'Lucía', 'Fernández', '', 'lucia@example.com', ''];
  expect(level('Fernández-1986-')).toBe('strong');
  expect(level('Fernández-1986-', personal)).toBe('guessable');
  expect(level('viajera-lucia-90', personal)).toBe('guessable');
  expect(level('fernandez-lucia', personal)).toBe('guessable');
  expect(level('CONTRASEÑA999999')).toBe('guessable');
  expect(level('mi lucia come paella', personal)).toBe('strong');
});

test('la barra crece con cada letra nueva y se llena a las 15', () => {
  const phrase = 'gatosporeltejado';
  const fills = [...phrase].map((_, i) => passwordStrength(phrase.slice(0, i + 1)).fill);
  expect(fills).toEqual([...fills].sort((a, b) => a - b));
  expect(fills[14]).toBe(1);
  expect(fills[13]).toBeLessThan(1);
});

test('solo frena las cortas y las fáciles, y dice por qué', () => {
  expect(passwordProblem('corta')).toBe('Usa al menos 15 caracteres.');
  expect(passwordProblem('123456789012345')).toMatch(/^Fácil de adivinar/);
  expect(passwordProblem('gato negro 12345')).toBeUndefined();
});
