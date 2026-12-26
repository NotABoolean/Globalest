// El mapa de Globalest: globo de puntos de lejos, calles limpias de cerca.
// Solo pinta lo que ayuda a situarse. Teselas de OpenFreeMap (datos de OpenStreetMap).
const COLOR_MAPA = {
  claro: { esfera: '#141414', punto: '#8C8C8C', tierra: '#F7F7F6', agua: '#DDE1E4', verde: '#ECEFEA', calle: '#FFFFFF', filo: '#E3E3E1', edificio: '#EFEFED', texto: '#5E5E5E', halo: '#F7F7F6', frontera: '#C9C9C6' },
  oscuro: { esfera: '#1C1C1C', punto: '#8C8C8C', tierra: '#161616', agua: '#0A0A0A', verde: '#1A1D1A', calle: '#2B2B2B', filo: '#161616', edificio: '#1D1D1D', texto: '#B4B4B4', halo: '#161616', frontera: '#3D3D3D' },
};

function estiloMapa(tema) {
  const c = COLOR_MAPA[tema];
  const amanece = (color) => ['interpolate', ['linear'], ['zoom'], 4, c.esfera, 4.5, color];
  const aparece = (z, valor = 1) => ['interpolate', ['linear'], ['zoom'], z, 0, z + 0.8, valor];
  const ancho = (...pares) => ['interpolate', ['exponential', 1.5], ['zoom'], ...pares];
  const calles = (clases) => ['match', ['get', 'class'], clases, true, false];
  const nombre = ['coalesce', ['get', 'name:es'], ['get', 'name:latin'], ['get', 'name']];
  const capa = (id, type, fuente, resto) => ({ id, type, source: 'mapa', 'source-layer': fuente, ...resto });
  const rotulo = (id, clases, minzoom, maxzoom, size) => capa(id, 'symbol', 'place', {
    minzoom, maxzoom, filter: calles(clases),
    layout: { 'text-field': nombre, 'text-font': ['Noto Sans Regular'], 'text-size': size, 'text-max-width': 8, 'text-padding': 6 },
    paint: { 'text-color': c.texto, 'text-halo-color': c.halo, 'text-halo-width': 1.4 },
  });
  // Ninguna capa del servidor empieza antes de 4.3: el globo se dibuja solo con nuestros puntos y no descarga mapa.
  return {
    version: 8,
    projection: { type: 'globe' },
    glyphs: 'https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf',
    sources: {
      mapa: { type: 'vector', url: 'https://tiles.openfreemap.org/planet', maxzoom: 13 }, // El nivel 14 trae cada portal y pesa hasta 600 KB por trozo: no compensa.,
      puntos: { type: 'geojson', data: { type: 'Feature', properties: {}, geometry: { type: 'MultiPoint', coordinates: PUNTOS } } },
    },
    layers: [
      { id: 'tierra', type: 'background', paint: { 'background-color': amanece(c.tierra) } },
      capa('verde', 'fill', 'landcover', { minzoom: 7, filter: calles(['wood', 'grass']), paint: { 'fill-color': c.verde, 'fill-opacity': aparece(7) } }),
      capa('parque', 'fill', 'park', { minzoom: 9, paint: { 'fill-color': c.verde } }),
      capa('agua', 'fill', 'water', { minzoom: 4.3, paint: { 'fill-color': c.agua, 'fill-opacity': ['interpolate', ['linear'], ['zoom'], 4.3, 0, 4.7, 1] } }),
      capa('rio', 'line', 'waterway', { minzoom: 9, filter: calles(['river', 'canal']), paint: { 'line-color': c.agua, 'line-width': ancho(9, 0.6, 16, 6) } }),
      capa('frontera', 'line', 'boundary', { minzoom: 4.3, filter: ['all', ['==', ['get', 'admin_level'], 2], ['!=', ['get', 'maritime'], 1]], paint: { 'line-color': c.frontera, 'line-opacity': aparece(4.3), 'line-width': 1 } }),
      capa('edificio', 'fill', 'building', { minzoom: 14, paint: { 'fill-color': c.edificio, 'fill-opacity': aparece(14) } }),
      capa('calle-filo', 'line', 'transportation', { minzoom: 12, filter: calles(['motorway', 'trunk', 'primary', 'secondary', 'tertiary', 'minor']), layout: { 'line-cap': 'round', 'line-join': 'round' }, paint: { 'line-color': c.filo, 'line-width': ancho(12, 1.2, 16, 13), 'line-opacity': aparece(12) } }),
      capa('calle-menor', 'line', 'transportation', { minzoom: 12.5, filter: calles(['tertiary', 'minor', 'path']), layout: { 'line-cap': 'round', 'line-join': 'round' }, paint: { 'line-color': c.calle, 'line-width': ancho(12.5, 0.6, 16, ['match', ['get', 'class'], 'path', 2, 9]) } }),
      capa('calle-mayor', 'line', 'transportation', { minzoom: 7, filter: calles(['motorway', 'trunk', 'primary', 'secondary']), layout: { 'line-cap': 'round', 'line-join': 'round' }, paint: { 'line-color': tema === 'claro' ? ['step', ['zoom'], '#E3E3E1', 12, '#FFFFFF'] : c.calle, 'line-width': ancho(7, 0.6, 12, 2.4, 16, 13), 'line-opacity': aparece(7) } }),
      { id: 'puntos', type: 'circle', source: 'puntos', maxzoom: 5, paint: { 'circle-color': c.punto, 'circle-pitch-alignment': 'map', 'circle-radius': ['interpolate', ['exponential', 2], ['zoom'], 0, 1.05, 1, 1.9, 2, 3.4, 4, 9], 'circle-opacity': ['interpolate', ['linear'], ['zoom'], 4, 1, 4.5, 0] } },
      capa('nombre-calle', 'symbol', 'transportation_name', { minzoom: 15, layout: { 'symbol-placement': 'line', 'text-field': nombre, 'text-font': ['Noto Sans Regular'], 'text-size': 11 }, paint: { 'text-color': c.texto, 'text-halo-color': c.halo, 'text-halo-width': 1.4 } }),
      rotulo('barrio', ['suburb', 'quarter', 'neighbourhood'], 12.5, 17, 12),
      rotulo('pueblo', ['town', 'village'], 9.5, 14, 12),
      rotulo('ciudad', ['city'], 5.5, 11.5, 13),
      rotulo('pais', ['country'], 4.4, 7, 13),
    ],
  };
}
