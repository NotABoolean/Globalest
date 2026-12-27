import { lang, tr } from '../i18n';
import { colors as appColors, palettes, themeCss, type PaletteColorName, type ThemeName } from '../theme';
import { mapPaint, mapStyle } from './mapStyle';
import { skyScript } from './skyScript';

/**
 * La página web que dibuja el mapa, con la librería MapLibre. Es la misma en todas partes: en el
 * navegador va dentro de un iframe y en el móvil dentro de un WebView (un navegador sin barra).
 *
 * De lejos es un globo y al acercarse se convierte en un mapa de calles. El zoom decide cuánto se
 * enseña; son los "niveles" que recibe la aplicación:
 *   0 mundo    los tours agrupados
 *   1 país     agrupados también
 *   2 ciudad   uno a uno: los principales con foto y el resto como puntos
 *   3 barrio   todos los que caben, con su precio
 *
 * La aplicación y el mapa viven separados y se hablan con mensajes:
 *  - la aplicación envía { type: 'tours' | 'select' | 'stops' | 'inset' | 'camera' | 'theme', ... };
 *  - el mapa envía { type: 'ready' | 'moved' | 'tour' | 'addStop' | 'moveStop' | 'stop', ... }.
 *
 * El tema también llega por mensaje ('theme'): se cambian los colores sin volver a cargar el mapa.
 *
 * Los nombres que escriben los usuarios se ponen siempre con textContent o setAttribute, nunca como
 * HTML: así un nombre con código dentro se ve como texto y no se ejecuta.
 */

// Dentro de la página los colores son variables CSS también en el móvil: son las de "themeCss".
const colors: Record<PaletteColorName | 'white', string> = {
  ...(Object.fromEntries(Object.keys(palettes.light).map((name) => [name, `var(--g-${name})`])) as Record<PaletteColorName, string>),
  white: String(appColors.white),
};

// Alrededor del globo: en claro, una sombra suave que lo despega del blanco; en oscuro, un brillo.
const SKY_CSS = `
:root { --halo: 0 0 0 1px rgba(0,0,0,.06), 0 8px 50px rgba(0,0,0,.09); }
:root[data-theme='dark'] { --halo: 0 0 0 1px rgba(255,255,255,.16), 0 0 70px 4px rgba(255,255,255,.16); }
#halo { transition: box-shadow .3s; }
`;

// Lo que dice el mapa, ya en el idioma elegido.
const texts = () => ({
  tours: tr('{n} tours'),
  group: tr('{n} tours: {name} y otros'),
  routes: tr('Rutas:'),
  zoomIn: tr('Acercar'),
  zoomOut: tr('Alejar'),
  lost: tr('El mapa ha perdido la aceleración gráfica. Recarga para volver a verlo.'),
  broken: tr('No se ha podido abrir el mapa en este dispositivo.'),
});

// Se ejecuta DENTRO de la página del mapa, no en la aplicación.
export const mapScript = (style: ReturnType<typeof mapStyle>): string => `
const TEXT = ${JSON.stringify(texts())};
const PAINT = ${JSON.stringify({ light: mapPaint('light'), dark: mapPaint('dark') })};
${skyScript}
const send = (message) => {
  const text = JSON.stringify(message);
  if (window.ReactNativeWebView) window.ReactNativeWebView.postMessage(text);
  else window.parent.postMessage(text, '*');
};
const WORLD = [-90, -180, 90, 180];
const RAD = Math.PI / 180;
const calm = matchMedia('(prefers-reduced-motion: reduce)').matches;
const box = document.getElementById('map');
const element = (tag, className, text) => {
  const node = document.createElement(tag);
  node.className = className;
  if (text !== undefined) node.textContent = text;
  return node;
};

function start() {
  /** El zoom con el que el globo entero cabe en el recuadro. */
  const worldZoom = () => {
    const radius = Math.max(60, Math.min(box.clientHeight * 0.38, box.clientWidth * 0.46));
    return Math.log2((radius * 2 * Math.PI) / 512);
  };
  const map = new maplibregl.Map({
    container: 'map',
    style: ${JSON.stringify(style)},
    center: [-3.7, 38],
    zoom: worldZoom(),
    minZoom: -1,
    maxZoom: 18,
    dragRotate: false,
    pitchWithRotate: false,
    attributionControl: false,
    fadeDuration: calm ? 0 : 200,
    locale: { 'NavigationControl.ZoomIn': TEXT.zoomIn, 'NavigationControl.ZoomOut': TEXT.zoomOut },
  });
  map.touchZoomRotate.disableRotation();
  map.keyboard.disableRotation();
  // Con el dedo se amplía pellizcando: los botones + y - solo hacen falta con ratón.
  const buttons = !matchMedia('(pointer: coarse)').matches && new maplibregl.NavigationControl({ showCompass: false });

  // El servicio que calcula los caminos pide que se le cite junto al mapa.
  const ROUTE_CREDIT = TEXT.routes + ' <a href="https://routing.openstreetmap.de/about.html" target="_blank" rel="noopener noreferrer">OSRM / FOSSGIS</a>';
  let credit = null;
  let routeCredited = null;
  function showCredit(withRoute) {
    if (routeCredited === withRoute) return;
    routeCredited = withRoute;
    if (credit) map.removeControl(credit);
    if (credit && buttons) map.removeControl(buttons);
    credit = new maplibregl.AttributionControl({ compact: false, customAttribution: withRoute ? ROUTE_CREDIT : undefined });
    map.addControl(credit, 'bottom-right');
    if (buttons) map.addControl(buttons, 'bottom-right'); // el último va encima
  }
  showCredit(false);

  const redrawSky = startSky(map, box);

  let tours = [];
  let selectedId = null;
  let inset = { top: 0, right: 0, bottom: 0, left: 0 }; // lo que tapan el buscador y la lista
  let editable = false;
  let ignoreClicksUntil = 0;
  let placed = false; // ¿se ha colocado ya la cámara alguna vez?
  let pendingCamera = null;
  let trip = 0; // número del último viaje: los anteriores se abandonan
  let travelling = false;

  // ---------- Qué se ve ----------
  const levelOf = (zoom) => (zoom < 4.2 ? 0 : zoom < 9.5 ? 1 : zoom < 13.6 ? 2 : 3);
  const level = () => levelOf(map.getZoom());
  /** El hueco libre del mapa. En el globo no hay lista: es todo el recuadro. */
  const free = () => {
    const i = level() ? inset : { top: 0, right: 0, bottom: 0, left: 0 };
    return { left: i.left, top: i.top, right: box.clientWidth - i.right, bottom: box.clientHeight - i.bottom };
  };
  /** Dónde cae un punto en pantalla, o null si no se ve. En el globo, lo de detrás no cuenta. */
  function onScreen(lat, lon) {
    const c = map.getCenter();
    const facing = Math.sin(lat * RAD) * Math.sin(c.lat * RAD) + Math.cos(lat * RAD) * Math.cos(c.lat * RAD) * Math.cos((lon - c.lng) * RAD);
    if (facing < (level() ? 0.2 : 0.34)) return null;
    const p = map.project([lon, lat]);
    const f = free();
    return p.x > f.left && p.x < f.right && p.y > f.top && p.y < f.bottom ? p : null;
  }

  // ---------- Pines ----------
  const pins = new Map();
  const GROUP = 40; // píxeles: de lejos, los tours más juntos que esto son un solo pin

  /** De lejos junta los tours vecinos. Llegan de más a menos importante, y el primero da la foto. */
  function visibleItems() {
    const items = [];
    for (const tour of tours) {
      const p = onScreen(tour.lat, tour.lon);
      if (!p) continue;
      const near = level() < 2 && items.find((i) => Math.hypot(i.p.x - p.x, i.p.y - p.y) < GROUP);
      if (near) near.members.push(tour);
      else items.push({ lead: tour, members: [tour], p });
    }
    for (const item of items) item.selected = item.members.some((t) => t.id === selectedId);
    // De lejos importa más el sitio con muchos tours. De cerca se respeta el orden en que llegaron.
    return items.sort((a, b) => b.selected - a.selected || b.members.length - a.members.length);
  }

  /** Los importantes eligen sitio primero: foto, si no cabe precio, y si tampoco, punto. */
  function arrange(items) {
    const taken = [];
    const fits = (r) => taken.every((t) => r.x + r.w < t.x || t.x + t.w < r.x || r.y + r.h < t.y || t.y + t.h < r.y);
    let photos = 0;
    const placedItems = [];
    for (const item of items) {
      const { p, lead, members, selected } = item;
      item.label = members.length > 1 ? TEXT.tours.replace('{n}', members.length) : lead.label;
      const w = item.label.length * 7.6 + 26;
      const photo = { x: p.x - 40, y: p.y - 34, w: 80, h: 82 };
      const text = { x: p.x - w / 2, y: p.y - 17, w, h: 34 };
      if (lead.photo && (selected || (photos < (box.clientWidth < 700 ? 5 : 8) && fits(photo)))) {
        photos++;
        taken.push(photo);
        placedItems.push([item, 'photo']);
      } else if ((level() !== 2 || selected || items.length < 7) && (selected || fits(text))) {
        taken.push(text);
        placedItems.push([item, 'text']);
      } else if (!taken.some((t) => p.x > t.x && p.x < t.x + t.w && p.y > t.y && p.y < t.y + t.h)) {
        placedItems.push([item, 'dot']); // si otro lo tapa, no se dibuja: saldrá al acercarse
      }
    }
    return placedItems;
  }

  function drawPins() {
    const placedItems = arrange(visibleItems());
    const alive = new Set(placedItems.map(([item]) => item.lead.id));
    for (const [id, pin] of pins) {
      if (!alive.has(id)) {
        pin.marker.remove();
        pins.delete(id);
      }
    }
    for (const [item, shape] of placedItems) {
      const { lead, members, label, selected } = item;
      const key = shape + '|' + label + '|' + (lead.photo || '');
      let pin = pins.get(lead.id);
      if (!pin || pin.key !== key) {
        if (pin) pin.marker.remove();
        const node = element('div', 'pin ' + shape);
        const button = element('button', '');
        button.type = 'button';
        button.setAttribute('aria-label', members.length > 1 ? TEXT.group.replace('{n}', members.length).replace('{name}', () => lead.name) : lead.name + ', ' + label);
        if (shape === 'photo' && (String(lead.photo || '').startsWith('https://') || String(lead.photo || '').startsWith('http://'))) {
          const img = new Image();
          img.alt = '';
          img.decoding = 'async';
          img.onload = () => img.classList.add('on');
          img.src = lead.photo;
          button.append(img, element('span', 'label', label));
        } else if (shape === 'photo' || shape === 'text') {
          button.textContent = label;
        }
        button.addEventListener('click', (e) => {
          e.stopPropagation(); // si no, el mapa creería que se ha tocado el suelo
          tapPin(pin.item);
        });
        node.append(button);
        node.style.zIndex = { photo: 3, text: 2, dot: 1 }[shape];
        pin = { key, node, marker: new maplibregl.Marker({ element: node, opacityWhenCovered: '0' }).setLngLat([lead.lon, lead.lat]).addTo(map) };
        pins.set(lead.id, pin);
      }
      pin.item = item;
      pin.node.classList.toggle('selected', selected);
    }
  }

  /**
   * Los tours de un grupo que están a unos 20 km del principal. Si son al menos "share" del grupo, mejor
   * viajar solo a esos: un tour suelto en la sierra dejaría la ciudad arrinconada en la pantalla.
   */
  function core({ lead, members }, share) {
    const near = members.filter((t) => Math.hypot(t.lat - lead.lat, (t.lon - lead.lon) * Math.cos(lead.lat * RAD)) < 0.18);
    return near.length >= members.length * share ? near : members;
  }
  const pointsOf = (list) => list.map((t) => [t.lat, t.lon]);

  function tapPin(item) {
    const { lead, members } = item;
    if (members.length > 1) {
      goTo({ points: pointsOf(core(item, 0.8)), maxZoom: 14, closer: true });
      return;
    }
    if (level() < 2) goTo({ lat: lead.lat, lon: lead.lon, zoom: 13 });
    send({ type: 'tour', id: lead.id });
  }

  // ---------- Contar a la aplicación qué se ve ----------
  const cities = new Map(); // las ciudades que han ido saliendo en el mapa, con su sitio

  /** La ciudad más cercana al centro. Su nombre ya viene dentro del mapa: no hay que pedirlo. */
  function placeName() {
    if (level() < 2 || !map.isSourceLoaded('map')) return null;
    for (const f of map.querySourceFeatures('map', { sourceLayer: 'place', filter: ['match', ['get', 'class'], ['city', 'town'], true, false] })) {
      const name = f.properties['name:${lang}'] || f.properties['name:latin'] || f.properties.name;
      if (name && f.geometry.type === 'Point') cities.set(name, { at: f.geometry.coordinates, reach: f.properties.class === 'city' ? 25000 : 6000 });
    }
    const f = free();
    const middle = map.unproject([(f.left + f.right) / 2, (f.top + f.bottom) / 2]);
    let best = null;
    for (const [name, { at, reach }] of cities) {
      const score = middle.distanceTo(new maplibregl.LngLat(at[0], at[1])) / reach;
      if (score < 1 && (!best || score < best.score)) best = { name, score };
    }
    return best && best.name;
  }

  /** El recuadro que se ve: [latMin, lonMin, latMax, lonMax]. */
  function visibleBox() {
    const f = free();
    const globeRadius = (512 * 2 ** map.getZoom()) / (2 * Math.PI);
    if (!level() || Math.hypot(box.clientWidth, box.clientHeight) / 2 > globeRadius * 0.9) return WORLD;
    const lats = [];
    const lons = [];
    for (const x of [f.left, (f.left + f.right) / 2, f.right]) {
      for (const y of [f.top, (f.top + f.bottom) / 2, f.bottom]) {
        const p = map.unproject([x, y]);
        lats.push(p.lat);
        lons.push(p.lng);
      }
    }
    let west = Math.min(...lons);
    let east = Math.max(...lons);
    // El backend no entiende recuadros que crucen el meridiano 180: ahí se pide la franja entera.
    if (west < -180 || east > 180) [west, east] = [-180, 180];
    return [Math.max(-90, Math.min(...lats)), west, Math.min(90, Math.max(...lats)), east].map((n) => Number(n.toFixed(5)));
  }

  /** El grupo de tours que está más al centro: es lo que la portada propone visitar. */
  function frontGroup() {
    let best = null;
    const c = { x: box.clientWidth / 2, y: box.clientHeight / 2 };
    for (const item of visibleItems()) {
      // Un sitio con muchos tours gana a otro con uno que esté un poco más centrado.
      const score = Math.hypot(item.p.x - c.x, item.p.y - c.y) - Math.min(item.members.length, 10) * 6;
      if (!best || score < best.score) best = { item, score };
    }
    if (!best) return null;
    const { lead } = best.item;
    const list = core(best.item, 0.5);
    return { id: lead.id, name: lead.name, count: list.length, points: pointsOf(list) };
  }

  let lastReport = '';
  function report() {
    const message = { type: 'moved', level: level(), box: visibleBox(), place: placeName(), front: level() ? null : frontGroup() };
    const text = JSON.stringify(message);
    if (text === lastReport) return;
    lastReport = text;
    send(message);
  }
  function refresh() {
    if (travelling || !placed) return;
    drawPins();
    report();
  }

  // Mientras el mapa se mueve no se pide ni se calcula nada: solo al cruzar de nivel o al parar.
  let shownLevel = level();
  map.on('zoom', () => {
    if (level() !== shownLevel) {
      shownLevel = level();
      refresh();
    }
  });
  map.on('moveend', refresh);
  map.on('idle', () => {
    if (!travelling && placed) report(); // el nombre de la ciudad llega con el mapa
  });

  // ---------- Moverse ----------
  /** Centro del mapa para que un punto quede en medio del hueco libre. */
  function centred(lat, lon, zoom) {
    const size = 512 * 2 ** zoom;
    const at = maplibregl.MercatorCoordinate.fromLngLat([lon, lat]);
    return new maplibregl.MercatorCoordinate(at.x - (inset.left - inset.right) / 2 / size, at.y - (inset.top - inset.bottom) / 2 / size).toLngLat();
  }

  /** Convierte un destino { lat, lon, zoom }, { points } o { world } en centro y zoom. */
  function destination(target) {
    const { points, lat, lon, zoom, maxZoom = 16, closer } = target;
    const home = { center: [map.getCenter().lng, 30], zoom: worldZoom() };
    if (target.world) return home;
    if (!points) return { center: centred(lat, lon, zoom || Math.max(map.getZoom(), 15)), zoom: zoom || Math.max(map.getZoom(), 15) };
    if (!points.length) return null;
    const bounds = new maplibregl.LngLatBounds();
    for (const [pLat, pLon] of points) bounds.extend([pLon, pLat]);
    // Repartidos por medio mundo: lo que mejor los enseña es el globo.
    if (bounds.getEast() - bounds.getWest() > 90 || bounds.getNorth() - bounds.getSouth() > 80) return { ...home, center: bounds.getCenter() };
    const gap = Math.min(48, box.clientWidth / 8, box.clientHeight / 8);
    const camera = map.cameraForBounds(bounds, {
      padding: { top: inset.top + gap, right: inset.right + gap, bottom: inset.bottom + gap, left: inset.left + gap },
      maxZoom,
    });
    if (!camera) return null;
    let to = closer ? Math.min(maxZoom, Math.max(camera.zoom, map.getZoom() + 1)) : camera.zoom;
    // Entre 3.6 y 4.7 el globo negro se está volviendo mapa claro: se pasa por ahí, pero no se para.
    if (to > 3.6 && to < 4.7) to = map.getZoom() < 3.5 ? 3.6 : 4.7;
    return { center: camera.center, zoom: to };
  }

  function goTo(target) {
    // Sin tamaño no se puede calcular el zoom: se guarda y se coloca en cuanto el recuadro lo tenga.
    if (box.clientWidth < 120 || box.clientHeight < 120) {
      pendingCamera = target;
      return;
    }
    pendingCamera = null;
    const to = destination(target);
    if (!to) return;
    const mine = ++trip;
    const wasPlaced = placed;
    placed = true;
    travelling = false;
    box.classList.add('placed');
    // La primera vez se coloca de golpe; después, viaja hasta el sitio.
    if (!wasPlaced || calm) {
      map.jumpTo(to);
      refresh();
      return;
    }
    const far = Math.abs(map.getZoom() - to.zoom) > 3 || map.getCenter().distanceTo(maplibregl.LngLat.convert(to.center)) > 60000;
    if (!far) {
      map.flyTo({ ...to, duration: 800 });
      return;
    }
    // Un vuelo largo descargaría todas las escalas intermedias, varios megas que nadie mira. En su lugar
    // el globo se acerca, se funde y aparece ya en el destino.
    travelling = true;
    const land = () => {
      if (mine !== trip) return;
      const view = map.getCanvasContainer();
      view.style.opacity = 0;
      setTimeout(() => {
        view.style.opacity = 1;
        if (mine !== trip) return;
        travelling = false;
        map.jumpTo(to);
        refresh();
      }, 180);
    };
    if (level() === 0 && to.zoom > 4.2) {
      map.once('moveend', land);
      map.easeTo({ center: to.center, zoom: 4, duration: 800 });
    } else {
      land();
    }
  }

  new ResizeObserver(() => {
    map.resize();
    redrawSky();
    if (pendingCamera) goTo(pendingCamera);
    else if (placed && !travelling && level() === 0) map.jumpTo({ zoom: worldZoom() });
    refresh();
  }).observe(box);

  // ---------- La ruta de un tour ----------
  let stopMarkers = [];
  function drawStops({ stops, legs, active, edit }) {
    editable = edit;
    document.body.classList.toggle('editable', edit);
    showCredit(!!legs);
    const points = stops.map((s) => [s.lon, s.lat]);
    map.getSource('route').setData({
      type: 'FeatureCollection',
      features: points.slice(0, -1).map((from, i) => {
        const leg = legs && legs[i];
        const path = [from, ...(leg || []).map(([lat, lon]) => [lon, lat]), points[i + 1]];
        return { type: 'Feature', properties: { walk: !!leg, insertAt: i + 1 }, geometry: { type: 'LineString', coordinates: path } };
      }),
    });
    for (const marker of stopMarkers) marker.remove();
    stopMarkers = stops.map((stop, i) => {
      const node = element('div', 'stop' + (i === active ? ' active' : ''), stops.length > 1 || edit ? i + 1 : '');
      node.title = stop.name;
      node.tabIndex = 0;
      node.setAttribute('role', 'button');
      node.setAttribute('aria-label', stop.name);
      node.style.zIndex = i === active ? 6 : 5;
      node.addEventListener('click', (e) => {
        e.stopPropagation();
        if (Date.now() >= ignoreClicksUntil) send({ type: 'stop', index: i });
      });
      node.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' || e.key === ' ') {
          e.preventDefault();
          send({ type: 'stop', index: i });
        }
      });
      const marker = new maplibregl.Marker({ element: node, draggable: edit }).setLngLat(points[i]).addTo(map);
      marker.on('dragend', () => {
        ignoreClicksUntil = Date.now() + 100; // soltar no es pulsar
        const { lat, lng } = marker.getLngLat().wrap();
        send({ type: 'moveStop', index: i, lat, lon: lng });
      });
      return marker;
    });
  }

  function addStop(lngLat, index) {
    const { lat, lng } = lngLat.wrap();
    send({ type: 'addStop', lat, lon: lng, index });
  }

  map.on('click', (e) => {
    // detail > 1 es el segundo clic de un doble clic: no debe añadir otra parada.
    if (!editable || Date.now() < ignoreClicksUntil || e.originalEvent.detail > 1) return;
    const line = map.queryRenderedFeatures(e.point, { layers: ['route-touch'] })[0];
    addStop(e.lngLat, line ? line.properties.insertAt : undefined);
  });

  // Como en Google Maps: se agarra la línea, un punto sigue al ratón y al soltarlo nace una parada.
  // Con el dedo no se arrastra: se toca la línea y la parada nace ahí (evento "click" de arriba).
  map.on('mousedown', 'route-touch', (e) => {
    if (!editable || e.originalEvent.button !== 0) return;
    e.preventDefault(); // el mapa no se mueve mientras se arrastra la línea
    const { insertAt } = e.features[0].properties;
    const from = e.point;
    let ghost = null;
    const follow = (move) => {
      if (!ghost && move.point.dist(from) < 4) return;
      ghost = ghost || new maplibregl.Marker({ element: element('div', 'ghost') }).setLngLat(move.lngLat).addTo(map);
      ghost.setLngLat(move.lngLat);
    };
    const drop = () => {
      window.removeEventListener('mouseup', drop);
      map.off('mousemove', follow);
      if (!ghost) return; // no se movió: es un clic
      ignoreClicksUntil = Date.now() + 100;
      addStop(ghost.getLngLat(), insertAt);
      ghost.remove();
    };
    map.on('mousemove', follow);
    window.addEventListener('mouseup', drop);
  });

  // ---------- Mensajes de la aplicación ----------
  const handlers = {
    tours(message) {
      tours = message.tours;
      refresh();
    },
    select({ id }) {
      selectedId = id;
      if (!travelling && placed) drawPins();
    },
    inset(message) {
      inset = message.inset;
      box.style.setProperty('--bottom', inset.bottom + 'px');
      refresh();
    },
    stops: drawStops,
    camera: goTo,
    theme({ name }) {
      const root = document.documentElement;
      if (!Object.hasOwn(PAINT, name) || root.dataset.theme === name) return;
      root.classList.add('theme-fade');
      root.dataset.theme = name;
      setTimeout(() => root.classList.remove('theme-fade'), 350);
      // MapLibre ya pasa poco a poco de un color a otro.
      for (const [id, paint] of Object.entries(PAINT[name])) {
        if (!map.getLayer(id)) continue; // los nombres de sitios solo están en las rutas
        for (const [property, value] of Object.entries(paint)) map.setPaintProperty(id, property, value);
      }
    },
  };
  window.receive = (message) => {
    if (message && typeof message.type === 'string' && Object.hasOwn(handlers, message.type)) handlers[message.type](message);
  };
  window.addEventListener('message', (e) => {
    if (!window.ReactNativeWebView && e.source === window.parent) {
      try {
        window.receive(JSON.parse(e.data));
      } catch {
        // Se ignoran mensajes malformados.
      }
    }
  });
  map.getCanvas().addEventListener('webglcontextlost', (e) => {
    e.preventDefault();
    box.classList.add('placed');
    if (!box.querySelector('.broken')) {
      box.append(element('p', 'broken', TEXT.lost));
    }
  });
  if (map.isStyleLoaded()) send({ type: 'ready' });
  else map.once('style.load', () => send({ type: 'ready' }));
}

try {
  start();
} catch {
  // Sin internet o sin aceleración gráfica no hay mapa, pero la lista de tours tiene que salir igual.
  box.classList.add('placed');
  box.append(element('p', 'broken', TEXT.broken));
  send({ type: 'moved', level: 1, box: WORLD, place: null, front: null });
}
`;

// Los botones y los créditos vienen pintados para fondo claro.
const DARK_CONTROLS = `
  [data-theme='dark'] .maplibregl-ctrl-group { background: ${colors.surface}; box-shadow: 0 0 0 1px #4A4A4A; }
  [data-theme='dark'] .maplibregl-ctrl-group button + button { border-top-color: ${colors.line}; }
  [data-theme='dark'] .maplibregl-ctrl-group .maplibregl-ctrl-icon { filter: invert(1); }
  [data-theme='dark'] .maplibregl-ctrl.maplibregl-ctrl-attrib { background: rgba(28,28,28,.8); color: ${colors.soft}; }
  [data-theme='dark'] .maplibregl-ctrl-attrib a { color: inherit; }
  [data-theme='dark'] .pin .label, [data-theme='dark'] .pin.text button { box-shadow: 0 0 0 1px #4A4A4A, 0 2px 8px rgba(0,0,0,.5); }
`;

const MAPLIBRE = 'https://unpkg.com/maplibre-gl@5.24.2/dist/maplibre-gl';

// Las claves "integrity" son la huella de cada archivo. Si alguien lo cambiara en el servidor
// externo, el navegador se negaría a usarlo.
const page = (detailed: boolean, theme: ThemeName): string => `<!doctype html>
<html lang="${lang}" data-theme="${theme}">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'unsafe-inline' https://unpkg.com blob:; worker-src blob:; style-src 'unsafe-inline' https://unpkg.com; connect-src https://tiles.openfreemap.org https://unpkg.com; img-src https: http: data: blob:; font-src https://tiles.openfreemap.org data:;">
<link rel="stylesheet" href="${MAPLIBRE}.css" integrity="sha256-qx5w1Z7EBGW65+cDDaLzzPKBM/1QLmK9WY7vut/XpzI=" crossorigin="">
<style>
  html, body, #map { height: 100%; margin: 0; }
  ${themeCss}
${SKY_CSS}
  body { background: ${detailed ? colors.mist : `radial-gradient(ellipse at 50% 50%, ${colors.skyCore}, ${colors.sky} 75%)`}; }
  #sky, #halo { position: absolute; }
  #sky { inset: 0; width: 100%; height: 100%; }
  #halo { left: 50%; top: 50%; width: 200px; height: 200px; border-radius: 50%; transform: translate(-50%, -50%) scale(1); transform-origin: center; will-change: transform; box-shadow: var(--halo); }
  #map { position: relative; opacity: 0; }
  #map.placed { opacity: 1; }
  #map.maplibregl-map { font: 500 13px/1.3 system-ui, sans-serif; color: ${colors.ink}; }
  .maplibregl-canvas-container { transition: opacity .18s; }
  .maplibregl-ctrl-bottom-right { bottom: var(--bottom, 0); }
  .maplibregl-ctrl-group { border-radius: 99px; overflow: hidden; }
  .maplibregl-ctrl-group button { width: 40px; height: 42px; }
  .editable .maplibregl-canvas-container.maplibregl-interactive { cursor: crosshair; }
  .broken { position: absolute; inset: 0; display: grid; place-items: center; margin: 0; color: ${colors.soft}; }

  /* El tamaño del pin dice cuánto importa: foto, texto o punto. */
  .pin button {
    position: absolute; transform: translate(-50%, -50%); display: grid; place-items: center;
    padding: 0; border: 0; font: inherit; color: inherit; cursor: pointer; transition: scale .18s;
  }
  .pin button::before { content: ''; position: absolute; width: 44px; height: 44px; border-radius: 50%; }
  .pin button:hover { scale: 1.1; }
  .pin button:focus-visible { outline: 2px solid ${colors.ink}; outline-offset: 2px; }
  .pin.photo button {
    width: 64px; height: 64px; box-sizing: border-box; border-radius: 50%;
    background: #8C8C8C; border: 3px solid ${colors.white}; box-shadow: 0 4px 14px rgba(0,0,0,.28);
    animation: grow .3s cubic-bezier(.2,1.2,.4,1) both;
  }
  .pin img { width: 58px; height: 58px; border-radius: 50%; object-fit: cover; opacity: 0; transition: opacity .25s; }
  .pin img.on { opacity: 1; }
  .pin .label {
    position: absolute; top: calc(100% - 9px); height: 24px; padding: 0 9px; border-radius: 12px;
    background: ${colors.surface}; box-shadow: 0 1px 4px rgba(0,0,0,.2); line-height: 24px; font-weight: 600; white-space: nowrap;
  }
  .pin.text button {
    height: 30px; padding: 0 11px; border-radius: 15px; background: ${colors.surface};
    box-shadow: 0 2px 7px rgba(0,0,0,.2); font-weight: 600; white-space: nowrap; animation: grow .25s both;
  }
  .pin.dot button {
    width: 14px; height: 14px; box-sizing: border-box; border-radius: 50%;
    background: ${colors.route}; border: 2px solid ${colors.white}; box-shadow: 0 1px 3px rgba(0,0,0,.35);
  }
  .pin.selected { z-index: 4 !important; }
  .pin.selected.photo button { border-color: ${colors.route}; }
  .pin.selected.text button, .pin.selected .label { background: ${colors.route}; color: ${colors.white}; }
  @keyframes grow { from { opacity: 0; scale: .5; } }

  .stop {
    display: grid; place-items: center; width: 30px; height: 30px; box-sizing: border-box; border-radius: 50%;
    background: ${colors.surface}; border: 4px solid ${colors.route}; font-weight: 700; cursor: pointer;
    box-shadow: 0 2px 6px rgba(0,0,0,.25);
  }
  .stop:focus-visible { outline: 2px solid ${colors.ink}; outline-offset: 2px; }
  /* Sin "scale": MapLibre coloca el número con "transform", y escalarlo también lo movería de sitio. */
  .stop.active { background: ${colors.route}; color: ${colors.white}; width: 39px; height: 39px; }
  .ghost { width: 18px; height: 18px; border-radius: 50%; background: ${colors.white}; border: 3px solid ${colors.route}; pointer-events: none; }
  @media (prefers-reduced-motion: reduce) { *, *::before { animation: none !important; transition: none !important; } }
${DARK_CONTROLS}
</style>
</head>
<body>
${detailed ? '' : '<canvas id="sky"></canvas><div id="halo"></div>'}
<div id="map"></div>
<script src="${MAPLIBRE}.js" integrity="sha256-6ZgdNFWrBbxJPxG37BYUjURFM1ci3B9I7/uKvM+Jbbk=" crossorigin=""></script>
<script>${mapScript(mapStyle(detailed, theme))}</script>
</body>
</html>`;

/** Para explorar: ligera. */
export const explorePage = (theme: ThemeName): string => page(false, theme);
/** Para dibujar o seguir una ruta: con todas las calles y los nombres de los sitios. */
export const routePage = (theme: ThemeName): string => page(true, theme);
