import { Appearance } from 'react-native';
import processBoxShadow from 'react-native/Libraries/StyleSheet/processBoxShadow';
import { applyTheme, colors, LIVE_THEME, palettes, shadow, themeCss } from '../theme';

test('los dos temas definen los mismos colores', () => {
  expect(Object.keys(palettes.dark)).toEqual(Object.keys(palettes.light));
  for (const name of Object.keys(palettes.light)) {
    expect(themeCss).toContain(`--g-${name}: ${palettes.light[name]};`);
    expect(themeCss).toContain(`--g-${name}: ${palettes.dark[name]};`);
  }
});

test('en el iPhone cada color lleva los dos temas, también dentro de una sombra', () => {
  expect(LIVE_THEME).toBe(true);
  expect(colors.page).toEqual({ dynamic: expect.objectContaining({ light: '#FFFFFF', dark: '#0D0D0D' }) });
  const layers = processBoxShadow(shadow.boxShadow);
  expect(layers).toHaveLength(2);
  expect(layers[0].color).toHaveProperty('dynamic');
});

test('elegir un tema avisa al sistema, y "null" vuelve a seguirlo', () => {
  const set = jest.spyOn(Appearance, 'setColorScheme').mockImplementation(() => {});
  applyTheme('dark');
  applyTheme(null);
  expect(set.mock.calls).toEqual([['dark'], ['auto']]);
  set.mockRestore();
});
