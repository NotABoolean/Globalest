import { lang } from '../i18n';
import { palettes, type ThemeName } from '../theme';

/**
 * El aspecto del mapa: de lejos, un globo hecho de puntos; de cerca, calles sin ruido, claras u
 * oscuras según el modo, para que destaquen los pines. Las teselas son de OpenFreeMap, con datos de OpenStreetMap.
 */

// Puntos de tierra sobre una espiral de Fibonacci de 7000: solo se guardan los que caen en tierra (sin la
// Antártida), como saltos en base 36. Costas de Natural Earth 1:50m, dominio público.
const SPIRAL = 7000;
const DOTS =
  'm 5 8 5 3 5 5 3 1 2 a 5 3 5 8 8 2 3 8 1 c 1 5 2 1 9 3 1 8 1 3 1 7 1 5 3 1 3 1 3 1 3 1 1 4 3 4 1 3 1 ' +
  '2 2 1 2 1 1 3 1 3 1 1 1 1 2 1 2 3 1 1 1 2 2 1 2 1 1 1 2 1 2 4 1 1 1 1 1 1 1 2 1 1 1 1 1 1 2 2 3 1 1 ' +
  '1 2 1 2 1 1 1 1 1 1 2 1 1 1 2 1 1 1 1 1 1 2 1 1 3 1 1 1 1 1 1 2 1 1 1 1 1 1 2 1 1 1 2 1 1 1 2 1 2 1 ' +
  '1 3 1 1 1 1 1 1 1 1 1 1 1 1 1 1 2 2 3 1 1 1 2 1 2 1 1 3 1 1 1 2 1 2 1 1 1 2 1 2 2 3 1 2 1 1 1 2 1 1 ' +
  '2 1 1 1 1 2 1 2 1 1 3 1 2 2 3 1 1 1 1 1 1 2 1 1 1 2 1 2 2 3 1 4 1 2 1 1 2 1 1 1 1 1 1 1 2 1 1 3 3 2 ' +
  '3 1 1 1 2 3 1 1 3 1 2 2 3 1 1 1 2 3 1 1 3 1 1 2 1 3 1 1 3 3 2 3 1 3 1 3 1 1 3 1 4 3 1 1 3 2 1 1 1 3 ' +
  '1 1 2 1 3 1 1 3 5 3 1 1 1 1 1 3 1 1 3 1 3 1 3 1 1 3 2 1 1 1 3 1 3 1 3 1 1 3 5 3 1 1 2 1 2 1 1 1 3 1 ' +
  '1 2 1 3 1 1 3 4 1 3 1 1 1 1 1 3 1 1 3 2 2 1 3 1 1 2 1 3 1 1 3 1 1 2 1 3 1 1 3 3 1 1 3 1 1 2 1 2 1 1 ' +
  '1 3 1 1 2 1 3 1 1 3 2 1 1 1 3 1 1 2 1 3 1 1 3 2 1 1 1 3 1 1 3 3 1 1 3 1 1 2 1 3 1 1 3 2 1 1 1 3 1 1 ' +
  '2 1 3 1 1 3 2 2 1 3 1 1 2 1 3 1 1 3 1 1 3 3 1 1 3 2 2 1 3 1 1 3 3 1 1 3 2 2 1 3 1 1 3 2 1 1 1 3 1 1 ' +
  '2 1 3 1 1 3 2 2 1 3 1 1 3 3 1 1 3 1 1 2 1 3 1 1 3 2 2 1 3 1 1 3 3 1 1 3 2 2 1 3 1 4 3 1 4 1 1 2 1 3 ' +
  '1 1 3 2 2 1 3 1 1 3 3 1 1 3 4 1 3 1 4 2 2 1 3 1 1 3 3 1 1 3 4 1 3 1 1 3 2 1 1 4 1 4 3 1 4 3 1 1 3 1 ' +
  '1 3 2 1 1 1 3 2 2 1 3 1 4 2 2 4 1 4 3 1 4 4 1 3 1 1 3 2 2 1 3 1 1 3 3 1 1 3 4 4 1 1 3 3 1 1 3 2 2 1 ' +
  '3 1 1 3 2 2 4 1 4 3 1 1 3 4 1 3 1 4 2 2 1 3 5 3 1 1 3 4 4 1 4 4 1 3 4 1 3 1 1 3 2 2 1 3 1 1 3 4 1 3 ' +
  '3 1 1 3 1 1 3 3 1 1 3 5 3 1 1 3 4 4 1 4 4 1 3 2 2 1 3 1 4 4 1 3 5 3 1 1 3 2 1 1 1 3 1 4 4 1 3 2 2 1 ' +
  '3 1 4 3 1 1 3 5 4 1 3 2 2 1 3 1 4 4 1 3 5 3 1 4 2 1 1 1 3 1 4 4 1 3 2 3 3 1 4 2 2 1 3 5 3 1 4 2 2 1 ' +
  '3 1 4 4 1 3 2 3 3 1 4 2 2 1 3 5 4 1 3 2 3 3 1 4 2 1 1 1 3 2 3 3 1 4 2 2 1 3 2 3 4 1 3 2 3 3 1 1 3 2 ' +
  '2 1 3 2 3 3 1 1 3 2 2 1 3 2 3 2 2 1 3 2 3 3 1 1 3 2 3 3 2 3 4 1 3 2 3 3 1 1 3 2 3 3 2 3 3 1 1 3 2 3 ' +
  '3 2 3 2 3 3 2 3 3 1 1 3 2 6 2 3 2 2 1 3 2 2 1 3 1 1 3 2 3 3 2 3 3 1 1 3 2 6 2 3 2 2 1 3 2 3 3 2 3 2 ' +
  '3 3 2 3 4 4 2 6 2 3 2 3 3 2 3 3 1 1 3 2 6 2 3 2 2 1 3 2 6 1 1 3 2 3 3 2 6 1 1 3 2 6 2 3 2 3 3 2 6 2 ' +
  '3 2 3 3 2 3 3 1 4 2 3 3 2 3 2 3 3 2 6 1 1 3 2 3 3 2 3 2 2 1 3 2 3 3 2 3 2 3 3 2 7 1 3 2 2 1 3 2 3 2 ' +
  '3 3 2 8 3 2 2 1 3 2 5 2 6 3 3 2 3 2 3 3 2 7 1 3 2 3 3 2 3 2 2 1 5 2 6 3 2 2 1 3 2 7 1 5 3 5 3 2 3 3 ' +
  '2 8 3 2 3 3 2 5 2 6 8 3 2 2 1 3 2 2 6 5 3 3 2 3 2 2 6 8 3 2 2 1 3 2 5 1 2 5 8 3 2 2 1 5 8 5 3 3 2 5 ' +
  '2 6 8 3 2 2 1 3 2 8 5 6 2 3 2 8 8 5 2 4 2 5 3 5 8 3 2 3 5 8 5 2 4 2 5 3 5 8 5 6 2 5 1 2 5 6 2 3 2 3 ' +
  '5 8 5 2 4 2 5 3 5 8 3 2 6 2 8 5 6 2 5 3 5 8 5 3 5 6 2 5 8 3 2 3 5 2 6 5 8 2 3 3 5 8 3 2 3 5 2 6 5 8 ' +
  '2 3 3 5 2 6 5 8 2 4 2 5 8 5 3 5 2 6 5 8 2 3 1 2 3 2 2 6 3 2 3 5 2 6 5 8 2 3 3 5 2 4 2 5 8 2 6 5 8 2 ' +
  '3 3 5 2 6 d 2 6 5 2 4 2 2 9 2 2 6 d 2 6 3 2 2 6 2 b 2 6 7 6 2 b 2 6 d 2 6 3 2 2 4 2 2 9 2 2 6 b 2 2 ' +
  '9 2 2 6 2 b 2 6 7 4 2 2 9 2 2 4 2 b 2 2 b 2 4 2 2 b 2 6 7 4 2 2 4 7 2 4 2 2 b 2 b 2 4 2 2 9 2 2 6 2 ' +
  '5 4 2 2 b 2 6 2 4 7 2 d 4 2 2 4 7 2 4 2 2 4 7 2 8 3 2 6 2 4 5 2 2 6 2 4 1 6 2 8 3 1 1 6 2 4 7 2 8 5 ' +
  '6 2 9 2 2 6 2 4 1 6 2 8 3 1 1 6 2 b 2 8 4 1 6 2 8 3 2 6 2 4 5 2 2 8 5 6 2 b 2 6 2 4 1 4 2 2 8 3 2 4 ' +
  '2 2 b 2 4 4 5 6 2 8 3 2 6 2 b 2 8 4 1 6 2 b 2 6 2 5 6 2 8 3 2 6 2 b 2 8 5 6 2 b 2 6 2 4 7 2 8 5 6 2 ' +
  'b 2 8 b 2 4 7 2 6 2 b 2 8 5 6 2 b 2 6 2 b 2 4 7 2 6 2 b 2 4 4 b 1 1 4 2 5 2 6 2 4 7 2 4 4 3 2 6 2 4 ' +
  '7 2 4 4 4 7 2 4 2 5 2 6 2 b 2 4 4 b 2 4 7 2 4 4 4 7 2 4 2 5 8 2 4 7 2 4 4 4 7 2 4 2 5 2 4 4 4 7 2 4 ' +
  '4 b 2 4 7 2 4 4 4 7 2 4 2 5 6 2 2 4 7 2 4 4 4 5 2 2 4 7 2 4 4 4 7 2 4 2 6 5 2 2 4 7 2 4 4 4 7 2 4 7 ' +
  '2 4 4 4 7 2 4 8 5 2 2 4 7 2 4 8 7 2 4 2 6 5 4 4 7 2 4 8 7 2 4 7 2 4 8 7 2 4 8 5 2 2 4 7 2 4 8 7 2 4 ' +
  '8 1 4 4 4 7 2 4 8 5 2 2 4 7 2 4 8 7 2 4 8 5 4 4 7 2 4 8 7 2 4 9 4 8 7 2 4 8 5 4 4 7 2 4 8 7 2 c 1 4 ' +
  '8 7 2 c 9 d 4 8 7 2 c 5 8 7 2 c m c 9 c m c 9 d l c m l d l 7 r l y 7 r x m 15 e y 15 e y 1j y 1j 2h';

function landPoints(): [number, number][] {
  let index = 0;
  return DOTS.split(' ').map((step): [number, number] => {
    index += parseInt(step, 36);
    const lon = ((((index * 137.50776405 - 180) % 360) + 540) % 360) - 180;
    const lat = (Math.asin(1 - (2 * (index + 0.5)) / SPIRAL) * 180) / Math.PI;
    return [Number(lon.toFixed(2)), Number(lat.toFixed(2))];
  });
}

type LayerSpec = {
  id: string;
  type: string;
  source?: string;
  'source-layer'?: string;
  minzoom?: number;
  maxzoom?: number;
  filter?: unknown[];
  layout?: Record<string, unknown>;
  paint: Record<string, unknown>;
};

type MapPaintColors = Record<
  'land' | 'water' | 'green' | 'road' | 'far' | 'edge' | 'building' | 'border' | 'label',
  string
>;

/** El globo, de lejos: la esfera y los puntos que dibujan la tierra. */
const GLOBES: Record<ThemeName, { sphere: string; dots: string }> = {
  dark: { sphere: '#19191B', dots: '#B4B4B4' },
  light: { sphere: '#F3F3F3', dots: '#4A4A4A' },
};
const PAINTS: Record<ThemeName, MapPaintColors> = {
  dark: { land: '#161616', water: '#0A0A0A', green: '#1A1D1A', road: '#2E2E2E', far: '#2E2E2E', edge: '#161616', building: '#1F1F1F', border: '#4A4A4A', label: '#B4B4B4' },
  light: { land: '#F7F7F6', water: '#DDE1E4', green: '#ECEFEA', road: '#FFFFFF', far: '#E3E3E1', edge: '#E3E3E1', building: '#EFEFED', border: '#C9C9C6', label: '#5E5E5E' },
};

const EMPTY = { type: 'FeatureCollection', features: [] };
const zoomed = (...stops: unknown[]) => ['interpolate', ['linear'], ['zoom'], ...stops];
const width = (...stops: unknown[]) => ['interpolate', ['exponential', 1.5], ['zoom'], ...stops];
const appear = (zoom: number) => zoomed(zoom, 0, zoom + 0.8, 1);
const classes = (list: string[]) => ['match', ['get', 'class'], list, true, false];
const localName = () => ['coalesce', ['get', `name:${lang}`], ['get', 'name:latin'], ['get', 'name']];
const round = { 'line-cap': 'round', 'line-join': 'round' };
const MAIN_ROADS = ['motorway', 'trunk', 'primary', 'secondary'];

const layer = (id: string, type: string, sourceLayer: string, rest: Omit<LayerSpec, 'id' | 'type' | 'source' | 'source-layer'>): LayerSpec => ({
  id,
  type,
  source: 'map',
  'source-layer': sourceLayer,
  ...rest,
});
const label = (
  paint: MapPaintColors,
  id: string,
  sourceLayer: string,
  size: number,
  rest: { minzoom?: number; maxzoom?: number; filter?: unknown[]; layout?: Record<string, unknown> },
): LayerSpec =>
  layer(id, 'symbol', sourceLayer, {
    ...rest,
    layout: { 'text-field': localName(), 'text-font': ['Noto Sans Regular'], 'text-size': size, 'text-max-width': 8, 'text-padding': 6, ...rest.layout },
    paint: { 'text-color': paint.label, 'text-halo-color': paint.land, 'text-halo-width': 1.4 },
  });

/**
 * "detailed" es para dibujar y seguir una ruta: descarga el último nivel de calles y los nombres de los
 * sitios. Para explorar no compensa: ese nivel pesa hasta 600 KB por trozo.
 */
export function mapStyle(detailed: boolean, theme: ThemeName) {
  const colors = palettes[theme];
  const GLOBE = GLOBES[theme];
  const PAINT = PAINTS[theme];
  const layers: LayerSpec[] = [
    { id: 'land', type: 'background', paint: { 'background-color': zoomed(4, GLOBE.sphere, 4.5, PAINT.land) } },
    layer('green', 'fill', 'landcover', { minzoom: 7, filter: classes(['wood', 'grass']), paint: { 'fill-color': PAINT.green, 'fill-opacity': appear(7) } }),
    layer('park', 'fill', 'park', { minzoom: 9, paint: { 'fill-color': PAINT.green } }),
    layer('water', 'fill', 'water', { minzoom: 4.3, paint: { 'fill-color': PAINT.water, 'fill-opacity': zoomed(4.3, 0, 4.7, 1) } }),
    layer('river', 'line', 'waterway', { minzoom: 9, filter: classes(['river', 'canal']), paint: { 'line-color': PAINT.water, 'line-width': width(9, 0.6, 16, 6) } }),
    layer('border', 'line', 'boundary', { minzoom: 4.3, filter: ['all', ['==', ['get', 'admin_level'], 2], ['!=', ['get', 'maritime'], 1]], paint: { 'line-color': PAINT.border, 'line-opacity': appear(4.3) } }),
    layer('building', 'fill', 'building', { minzoom: 14, paint: { 'fill-color': PAINT.building, 'fill-opacity': appear(14) } }),
    layer('road-edge', 'line', 'transportation', { minzoom: 12, filter: classes([...MAIN_ROADS, 'tertiary', 'minor']), layout: round, paint: { 'line-color': PAINT.edge, 'line-width': width(12, 1.2, 16, 13), 'line-opacity': appear(12) } }),
    layer('road-minor', 'line', 'transportation', { minzoom: 12.5, filter: classes(['tertiary', 'minor', 'path']), layout: round, paint: { 'line-color': PAINT.road, 'line-width': width(12.5, 0.6, 16, ['match', ['get', 'class'], 'path', 2, 9]) } }),
    layer('road-main', 'line', 'transportation', { minzoom: 7, filter: classes(MAIN_ROADS), layout: round, paint: { 'line-color': ['step', ['zoom'], PAINT.far, 12, PAINT.road], 'line-width': width(7, 0.6, 12, 2.4, 16, 13), 'line-opacity': appear(7) } }),
    { id: 'dots', type: 'circle', source: 'dots', maxzoom: 5, paint: { 'circle-color': GLOBE.dots, 'circle-pitch-alignment': 'map', 'circle-radius': ['interpolate', ['exponential', 2], ['zoom'], 0, 0.75, 1, 1.35, 2, 2.4, 4, 6.4], 'circle-opacity': zoomed(4, 1, 4.5, 0) } },
    label(PAINT, 'street-name', 'transportation_name', 11, { minzoom: 15, layout: { 'symbol-placement': 'line' } }),
    ...(detailed ? [label(PAINT, 'poi-name', 'poi', 11, { minzoom: 15.5, filter: ['<=', ['get', 'rank'], 20] })] : []),
    label(PAINT, 'district-name', 'place', 12, { minzoom: 12.5, maxzoom: 17, filter: classes(['suburb', 'quarter', 'neighbourhood']) }),
    label(PAINT, 'town-name', 'place', 12, { minzoom: 9.5, maxzoom: 14, filter: classes(['town', 'village']) }),
    label(PAINT, 'city-name', 'place', 13, { minzoom: 5.5, maxzoom: 11.5, filter: classes(['city']) }),
    label(PAINT, 'country-name', 'place', 13, { minzoom: 4.4, maxzoom: 7, filter: classes(['country']) }),
    // La ruta de un tour: un borde del color del suelo y encima la línea. Sin camino calculado, recta discontinua.
    { id: 'route-edge', type: 'line', source: 'route', filter: ['get', 'walk'], layout: round, paint: { 'line-color': colors.page, 'line-width': 9 } },
    { id: 'route-walk', type: 'line', source: 'route', filter: ['get', 'walk'], layout: round, paint: { 'line-color': colors.route, 'line-width': 5 } },
    { id: 'route-straight', type: 'line', source: 'route', filter: ['!', ['get', 'walk']], paint: { 'line-color': colors.soft, 'line-width': 3, 'line-dasharray': [2, 2.6] } },
    // Invisible y más ancha: hace fácil agarrar la ruta con el ratón o tocarla con el dedo.
    { id: 'route-touch', type: 'line', source: 'route', layout: round, paint: { 'line-color': '#FFFFFF', 'line-width': 26, 'line-opacity': 0.01 } },
  ];
  return {
    version: 8,
    projection: { type: 'globe' },
    glyphs: 'https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf',
    sources: {
      map: { type: 'vector', url: 'https://tiles.openfreemap.org/planet', maxzoom: detailed ? 14 : 13 },
      dots: { type: 'geojson', data: { type: 'Feature', properties: {}, geometry: { type: 'MultiPoint', coordinates: landPoints() } } },
      route: { type: 'geojson', data: EMPTY },
    },
    // Ninguna capa de "map" empieza antes de 4.3: el globo se dibuja solo con los puntos de aquí y no
    // descarga nada.
    layers,
  };
}

/** Los colores de cada capa en un tema: { capa: { propiedad: color } }. Es lo único que cambia de uno a otro. */
export function mapPaint(theme: ThemeName): Record<string, Record<string, unknown>> {
  return Object.fromEntries(
    mapStyle(true, theme).layers.map(({ id, paint }) => [
      id,
      Object.fromEntries(Object.entries(paint).filter(([property]) => property.endsWith('-color'))),
    ]),
  );
}
