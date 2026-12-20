import { colors } from '../theme';

/**
 * La página web que dibuja el mapa, con la librería Leaflet. Es la misma en todas partes: en el
 * navegador va dentro de un iframe y en el móvil dentro de un WebView (un navegador sin barra).
 *
 * La aplicación y el mapa viven separados y se hablan con mensajes:
 *  - la aplicación envía { type: 'tours' | 'stops' | 'camera', ... } y el mapa se repinta;
 *  - el mapa envía { type: 'ready' | 'moved' | 'tour' | 'addStop' | 'moveStop' | 'stop', ... }.
 *
 * Los nombres que escriben los usuarios se ponen siempre con textContent o title, nunca como HTML:
 * así un nombre con código dentro se ve como texto y no se ejecuta.
 */

// Se ejecuta DENTRO de la página del mapa, no en la aplicación.
const script = `
const COLORS = ${JSON.stringify({ sea: colors.primary, route: colors.route, soft: colors.soft })};
const send = (message) => {
  const text = JSON.stringify(message);
  if (window.ReactNativeWebView) window.ReactNativeWebView.postMessage(text);
  else window.parent.postMessage(text, '*');
};

const map = L.map('map', { zoomControl: false, worldCopyJump: true, minZoom: 2, maxBounds: [[-85, -1e5], [85, 1e5]], maxBoundsViscosity: 1 }).setView([30, 0], 2);
L.control.zoom({ position: 'topright' }).addTo(map);
map.attributionControl.setPrefix(false);
L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
  maxZoom: 19,
  attribution: '&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener noreferrer">OpenStreetMap</a>',
}).addTo(map);

const tourLayer = L.layerGroup().addTo(map);
const lineLayer = L.layerGroup().addTo(map);
const stopLayer = L.layerGroup().addTo(map);
// El servicio que calcula los caminos pide que se le cite junto al mapa.
const ROUTE_CREDIT = 'Rutas: <a href="https://routing.openstreetmap.de/about.html" target="_blank" rel="noopener noreferrer">OSRM / FOSSGIS</a> · ' +
  '<a href="https://www.openstreetmap.org/fixthemap" target="_blank" rel="noopener noreferrer">Corregir el mapa</a>';
let editable = false;
let placed = false; // si el mapa ya se ha colocado alguna vez
let pendingCamera = null;
let ignoreClicksUntil = 0;
let touched = false; // solo se avisa de los movimientos que hace la persona, no de los de la aplicación

const element = (className, text) => {
  const node = document.createElement('div');
  node.className = className;
  node.textContent = text;
  return node;
};

const handlers = {
  // Precios sobre el mapa. El elegido va relleno y por encima de los demás.
  tours({ tours, selectedId }) {
    tourLayer.clearLayers();
    for (const tour of tours) {
      const selected = tour.id === selectedId;
      L.marker([tour.lat, tour.lon], {
        icon: L.divIcon({ className: '', iconSize: [0, 0], html: element('price' + (selected ? ' selected' : ''), tour.label) }),
        title: tour.name,
        alt: tour.name,
        zIndexOffset: selected ? 1000 : 0,
      }).on('click', () => send({ type: 'tour', id: tour.id })).addTo(tourLayer);
    }
  },

  // Paradas numeradas y la línea que las une.
  stops({ stops, legs, active, edit }) {
    editable = edit;
    document.body.classList.toggle('editable', edit);
    stopLayer.clearLayers();
    lineLayer.clearLayers();
    map.attributionControl.removeAttribution(ROUTE_CREDIT);
    if (legs) map.attributionControl.addAttribution(ROUTE_CREDIT);

    const points = stops.map((s) => [s.lat, s.lon]);
    for (let i = 0; i < points.length - 1; i++) {
      const leg = legs && legs[i];
      const path = [points[i], ...(leg || []), points[i + 1]];
      if (leg) {
        L.polyline(path, { color: '#fff', weight: 9, interactive: false }).addTo(lineLayer);
        L.polyline(path, { color: COLORS.route, weight: 5, interactive: false }).addTo(lineLayer);
      } else {
        // Sin camino calculado: línea recta discontinua.
        L.polyline(path, { color: COLORS.soft, weight: 3, dashArray: '6 8', interactive: false }).addTo(lineLayer);
      }
      if (edit) {
        // Línea invisible y más ancha: hace fácil agarrar la ruta.
        L.polyline(path, { weight: 26, opacity: 0 })
          .on('mousedown', (e) => dragLine(e, i + 1))
          .on('click', (e) => {
            L.DomEvent.stop(e);
            if (Date.now() >= ignoreClicksUntil) addStop(e.latlng, i + 1);
          })
          .addTo(lineLayer);
      }
    }

    stops.forEach((stop, i) => {
      const marker = L.marker(points[i], {
        icon: L.divIcon({
          className: '',
          iconSize: [30, 30],
          html: element('stop' + (i === active ? ' active' : ''), stops.length > 1 || edit ? i + 1 : ''),
        }),
        draggable: edit,
        title: stop.name,
        alt: stop.name,
        zIndexOffset: i === active ? 1000 : 0,
      });
      marker.on('click', () => send({ type: 'stop', index: i }));
      marker.on('dragend', () => {
        const { lat, lng } = marker.getLatLng().wrap();
        send({ type: 'moveStop', index: i, lat, lon: lng });
      });
      marker.addTo(stopLayer);
    });
  },

  // Mueve la cámara: a un punto { lat, lon, zoom } o a un grupo de puntos { points }.
  camera(target) {
    // Sin tamaño no se puede calcular el zoom: se guarda y se coloca en cuanto el recuadro lo tenga.
    map.invalidateSize({ pan: false });
    const { x, y } = map.getSize();
    if (x < 120 || y < 120) {
      pendingCamera = target;
      return;
    }
    pendingCamera = null;
    const { points, lat, lon, zoom } = target;
    // La primera vez se coloca de golpe; después, viaja hasta el sitio.
    const animate = placed && !matchMedia('(prefers-reduced-motion: reduce)').matches;
    placed = true;
    touched = false;
    if (points) {
      if (points.length) map.flyToBounds(points, { padding: [40, 40], maxZoom: 16, duration: 0.8, animate });
    } else {
      map.flyTo([lat, lon], zoom || Math.max(map.getZoom(), 15), { duration: 0.8, animate });
    }
  },
};

function addStop(latlng, index) {
  const { lat, lng } = latlng.wrap();
  send({ type: 'addStop', lat, lon: lng, index });
}

map.on('click', (e) => {
  // detail > 1 es el segundo clic de un doble clic: no debe añadir otra parada.
  if (editable && Date.now() >= ignoreClicksUntil && !(e.originalEvent.detail > 1)) addStop(e.latlng);
});

map.on('moveend', () => {
  if (!touched) return;
  const center = map.getCenter().wrap();
  send({ type: 'moved', lat: center.lat, lon: center.lng, radiusMeters: map.distance(map.getCenter(), map.getBounds().getNorthEast()) });
});
for (const gesture of ['pointerdown', 'wheel', 'keydown']) {
  document.addEventListener(gesture, () => { touched = true; }, { capture: true, passive: true });
}

// Como en Google Maps: se agarra la línea, un punto sigue al ratón y al soltarlo nace una parada.
// Con el dedo no se arrastra: se toca la línea y la parada nace ahí (evento "click" de arriba).
function dragLine(event, insertAt) {
  if (event.originalEvent.button !== 0) return;
  event.originalEvent.preventDefault();
  map.dragging.disable();
  const start = event.containerPoint;
  let ghost = null;
  const follow = (e) => {
    if (!ghost && e.containerPoint.distanceTo(start) < 4) return;
    ghost = ghost || L.circleMarker(e.latlng, { radius: 9, color: COLORS.route, weight: 3, fillColor: '#fff', fillOpacity: 1, interactive: false }).addTo(map);
    ghost.setLatLng(e.latlng);
  };
  const drop = () => {
    window.removeEventListener('mouseup', drop);
    map.off('mousemove', follow);
    map.dragging.enable();
    if (!ghost) return; // no se movió: es un clic
    ignoreClicksUntil = Date.now() + 100;
    addStop(ghost.getLatLng(), insertAt);
    ghost.remove();
  };
  map.on('mousemove', follow);
  window.addEventListener('mouseup', drop);
}

window.receive = (message) => {
  if (message && typeof message.type === 'string' && Object.hasOwn(handlers, message.type)) {
    handlers[message.type](message);
  }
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
new ResizeObserver(() => {
  map.invalidateSize();
  if (pendingCamera) handlers.camera(pendingCamera);
}).observe(document.getElementById('map'));
send({ type: 'ready' });
`;

const LEAFLET = 'https://unpkg.com/leaflet@1.9.4/dist/leaflet';

// Las claves "integrity" son la huella de cada archivo. Si alguien lo cambiara en el servidor
// externo, el navegador se negaría a usarlo.
export const leafletPage = `<!doctype html>
<html lang="es">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
<link rel="stylesheet" href="${LEAFLET}.css" integrity="sha256-p4NxAoJBhIIN+hmNHrzRCf9tD/miZyoHS5obTRR9BMY=" crossorigin="">
<style>
  html, body, #map { height: 100%; margin: 0; background: ${colors.mist}; }
  .leaflet-container { font: 500 13px/1.3 system-ui, sans-serif; }
  /* Mapa más suave para que destaquen la ruta y los precios. */
  .leaflet-tile-pane { filter: saturate(.55) brightness(1.04); }
  .leaflet-bar a { color: ${colors.ink}; }
  /* Con el dedo se amplía pellizcando: los botones + y - solo hacen falta con ratón. */
  @media (pointer: coarse) { .leaflet-control-zoom { display: none; } }
  .editable .leaflet-grab { cursor: crosshair; }
  .price {
    position: absolute; transform: translate(-50%, -50%);
    padding: 6px 10px; border-radius: 99px; white-space: nowrap; border: 1px solid rgba(0,0,0,.08);
    background: #fff; color: ${colors.ink}; font-weight: 700;
    box-shadow: 0 2px 8px rgba(0,0,0,.2); transition: background .15s, color .15s;
  }
  .price:hover, .price.selected { background: ${colors.primary}; color: #fff; }
  .price.selected { box-shadow: 0 0 0 3px #fff, 0 4px 14px rgba(0,0,0,.35); }
  .stop {
    width: 30px; height: 30px; box-sizing: border-box; border-radius: 50%;
    background: ${colors.white}; color: ${colors.ink}; border: 4px solid ${colors.route};
    font-weight: 700; line-height: 22px; text-align: center;
    box-shadow: 0 2px 6px rgba(0,0,0,.25); transition: transform .2s;
  }
  .stop.active { background: ${colors.route}; transform: scale(1.3); }
  @media (prefers-reduced-motion: reduce) { .stop, .price { transition: none; } }
</style>
</head>
<body>
<div id="map"></div>
<script src="${LEAFLET}.js" integrity="sha256-20nQCchB9co0qIjJZRGuk2/Z9VM+kNiyxNV1lvTlZBo=" crossorigin=""></script>
<script>${script}</script>
</body>
</html>`;
