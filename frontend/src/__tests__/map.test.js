import { covers, inBox, placeCorners, widen, WORLD } from '../map/box';
import { explorePage as buildExplore, routePage as buildRoute } from '../map/mapPage';
import { mapPaint } from '../map/mapStyle';

const explorePage = buildExplore('light');
const routePage = buildRoute('dark');

const MADRID = [40.3, -3.8, 40.5, -3.6];
const tour = { latitude: 40.4, longitude: '-3.7' };

test('inBox acepta coordenadas en texto y deja fuera lo que no está', () => {
  expect(inBox(tour, MADRID)).toBe(true);
  expect(inBox({ latitude: 41.4, longitude: 2.17 }, MADRID)).toBe(false);
});

test('widen agranda el recuadro sin salirse del mundo', () => {
  const [south, west, north, east] = widen([0, 0, 10, 20], 0.5);
  expect([south, west, north, east]).toEqual([-5, -10, 15, 30]);
  expect(widen(WORLD)).toEqual(WORLD);
});

test('solo se vuelve a preguntar si falta algo de la zona que se ve', () => {
  const complete = { asked: WORLD, box: WORLD, tours: [tour], total: 1 };
  expect(covers(null, MADRID)).toBe(false);
  expect(covers(complete, MADRID)).toBe(true); // están todos: al acercarse no hace falta nada
  const partial = { ...complete, total: 900 };
  expect(covers(partial, MADRID)).toBe(false); // el backend se dejó tours: hay que pedir los de aquí
  expect(covers(partial, WORLD)).toBe(true); // pero no se repite la misma pregunta sin parar
  expect(covers({ ...complete, box: MADRID, asked: MADRID }, WORLD)).toBe(false);
});

test('un lugar encontrado por su nombre se convierte en un recuadro a su alrededor', () => {
  const [[south, west], [north, east]] = placeCorners({ lat: 60, lon: 10, radiusMeters: 11132 });
  expect(north - south).toBeCloseTo(0.2);
  expect(east - west).toBeCloseTo(0.4); // a 60 grados, un grado de longitud mide la mitad
});

test('el código que va dentro de las páginas del mapa se puede ejecutar', () => {
  for (const page of [explorePage, routePage]) {
    const script = page.match(/<script>([\s\S]*)<\/script>/)[1];
    expect(() => new Function(script)).not.toThrow();
  }
  expect(explorePage).toContain('"maxzoom":13');
  expect(routePage).toContain('"maxzoom":14');
});

test('el cielo solo está detrás del globo, no en los mapas de rutas', () => {
  expect(explorePage).toContain('<canvas id="sky">');
  expect(routePage).not.toContain('<canvas id="sky">');
});

test('las páginas del mapa incluyen política CSP y validación de esquema en fotos', () => {
  for (const page of [explorePage, routePage]) {
    expect(page).toContain('http-equiv="Content-Security-Policy"');
    expect(page).toContain('integrity="sha256-');
    expect(page).toContain('webglcontextlost');
  }
});

test('los dos temas pintan las mismas capas del mapa, para poder pasar de uno a otro sin recargarlo', () => {
  const shape = (theme) => Object.entries(mapPaint(theme)).map(([id, paint]) => [id, Object.keys(paint)]);
  expect(shape('dark')).toEqual(shape('light'));
  expect(mapPaint('dark')).not.toEqual(mapPaint('light'));
  expect(explorePage).toContain('data-theme="light"');
  expect(routePage).toContain('data-theme="dark"');
  expect(explorePage).not.toContain('[object Object]');
});
