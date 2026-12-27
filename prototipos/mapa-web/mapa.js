// Prototipo. La idea: el zoom decide cuánto se enseña y cuánto se puede buscar.
//   0 mundo   lugares con tours
//   1 país    lugares y lo mejor de la zona visible
//   2 ciudad  tours; los principales con foto, el resto como punto. Aparecen las categorías
//   3 barrio  todos los tours, con precio. Aparecen "Hoy", "Gratis" y "Menos de 2 h"
const $ = (id) => document.getElementById(id);
const crea = (etiqueta, clase, texto) => { const n = document.createElement(etiqueta); if (clase) n.className = clase; if (texto) n.textContent = texto; return n; };
const url = new URLSearchParams(location.search);
const calma = matchMedia('(prefers-reduced-motion: reduce)').matches;
const estrecho = () => innerWidth < 900;
const llano = (s) => s.toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
const cuantos = (n) => n + (n === 1 ? ' tour' : ' tours');
const precio = (t) => t.eur ? t.eur.toLocaleString('es-ES', { minimumFractionDigits: t.eur % 1 ? 2 : 0 }) + '\u00a0€' : 'Gratis';
const horas = (t) => Math.floor(t.h) + '\u00a0h' + (t.h % 1 ? ' 30\u00a0min' : '');
const porPeso = (a, b) => b.peso - a.peso;

const LUGARES = [...new Set(TOURS.map((t) => t.lugar))].map((nombre) => {
  const tours = TOURS.filter((t) => t.lugar === nombre).sort(porPeso);
  const cerca = tours.filter((t) => Math.hypot(t.lat - tours[0].lat, t.lon - tours[0].lon) < 0.2);
  return { id: 'l-' + nombre, nombre, tours, lat: tours[0].lat, lon: tours[0].lon, peso: tours[0].peso, foto: tours[0].foto, color: tours[0].color,
    caja: [[Math.min(...cerca.map((t) => t.lon)), Math.min(...cerca.map((t) => t.lat))], [Math.max(...cerca.map((t) => t.lon)), Math.max(...cerca.map((t) => t.lat))]] };
});
const FILTROS = [
  { id: 'gastronomia', nombre: 'Gastronomía', nivel: 2, pasa: (t) => t.cat === 'gastronomia' },
  { id: 'cultura', nombre: 'Cultura', nivel: 2, pasa: (t) => t.cat === 'cultura' },
  { id: 'miradores', nombre: 'Miradores', nivel: 2, pasa: (t) => t.cat === 'miradores' },
  { id: 'hoy', nombre: 'Hoy', nivel: 3, pasa: (t) => t.hoy },
  { id: 'gratis', nombre: 'Gratis', nivel: 3, pasa: (t) => !t.eur },
  { id: 'corto', nombre: 'Menos de 2 h', nivel: 3, pasa: (t) => t.h < 2 },
];

const estado = { nivel: 0, activos: new Set(), texto: '', elegido: null, tema: url.get('tema') || (matchMedia('(prefers-color-scheme: dark)').matches ? 'oscuro' : 'claro') };
const pines = new Map();

const radio = estrecho() ? innerWidth * 0.46 : Math.min(innerHeight * 0.4, innerWidth * 0.3);
const LAT = 38, zoomMundo = Math.log2(radio * 2 * Math.PI / 512);
const mapa = new maplibregl.Map({
  container: 'mapa', style: estiloMapa(estado.tema), center: [-3.7, LAT], zoom: zoomMundo, minZoom: Math.min(zoomMundo - 0.4, 0.6), maxZoom: 17.5,
  attributionControl: { compact: false }, dragRotate: false, pitchWithRotate: false, fadeDuration: calma ? 0 : 200,
});
mapa.touchZoomRotate.disableRotation();

// ---------- Fotos: se piden solo cuando se van a ver, y al tamaño justo ----------
function foto(t, medida, clase) {
  const marco = crea('span', clase); // Pin y lista comparten miniatura: se descarga una sola vez.
  if (!t.foto) { marco.classList.add('sin'); return marco; }
  marco.style.setProperty('--c', t.color); // Mientras llega se ve su color medio, sin saltos.
  marco.style.background = t.color;
  const img = new Image();
  img.alt = ''; img.decoding = 'async';
  if (medida === 'mini' && clase === 'foto') img.loading = 'lazy';
  img.onload = () => img.classList.add('lista-ya');
  img.src = `fotos/${t.foto}-${medida}.webp`;
  marco.append(img);
  return marco;
}

// ---------- Qué hay en pantalla ----------
const nivelDe = (z) => z < 4.2 ? 0 : z < 9.5 ? 1 : z < 13.6 ? 2 : 3;
function margen() {
  if (estado.nivel === 0) return { left: 0, right: 0, top: 0, bottom: 0 };
  return estrecho() ? { left: 0, right: 0, top: 160, bottom: $('panel').offsetHeight } : { left: 390, right: 0, top: estado.nivel > 1 ? 150 : 90, bottom: 0 };
}
function deFrente(lat, lon) { // En el globo, lo que queda por detrás no cuenta.
  const c = mapa.getCenter(), r = Math.PI / 180;
  return Math.sin(lat * r) * Math.sin(c.lat * r) + Math.cos(lat * r) * Math.cos(c.lat * r) * Math.cos((lon - c.lng) * r) > (estado.nivel ? 0.2 : 0.34);
}
function visible(x) {
  if (!deFrente(x.lat, x.lon)) return null;
  const p = mapa.project([x.lon, x.lat]), m = margen();
  return p.x > m.left && p.x < innerWidth - m.right && p.y > m.top && p.y < innerHeight - m.bottom ? p : null;
}
function encajan() {
  const q = llano(estado.texto.trim());
  const activos = FILTROS.filter((f) => estado.activos.has(f.id) && f.nivel <= estado.nivel);
  const temas = activos.filter((f) => f.nivel === 2), resto = activos.filter((f) => f.nivel === 3);
  return TOURS.filter((t) => (!q || estado.nivel === 0 || llano(t.titulo + ' ' + t.lugar + ' ' + t.cat).includes(q))
    && (!temas.length || temas.some((f) => f.pasa(t))) && resto.every((f) => f.pasa(t))).sort(porPeso);
}

// ---------- Pines ----------
function reparte(cosas) { // Los más importantes eligen sitio primero. Quien no cabe se queda en punto.
  const ocupado = [], maxFotos = estrecho() ? 5 : 8, hechos = [];
  let fotos = 0;
  const cabe = (c) => ocupado.every((o) => c.x + c.w < o.x || o.x + o.w < c.x || c.y + c.h < o.y || o.y + o.h < c.y);
  for (const { x, p } of cosas) {
    const elegido = estado.elegido === x.id;
    const conFoto = { x: p.x - 40, y: p.y - 34, w: 80, h: 82 }, ancho = (x.nombre ? x.nombre.length * 7.6 + 24 : 62), conTexto = { x: p.x - ancho / 2, y: p.y - 17, w: ancho, h: 34 };
    if (x.foto && (elegido || (fotos < maxFotos && cabe(conFoto)))) { fotos++; ocupado.push(conFoto); hechos.push([x, 'foto']); }
    else if ((estado.nivel !== 2 || elegido || cosas.length < 7) && cabe(conTexto)) { ocupado.push(conTexto); hechos.push([x, 'texto']); }
    else if (!ocupado.some((o) => p.x > o.x && p.x < o.x + o.w && p.y > o.y && p.y < o.y + o.h)) hechos.push([x, 'punto']); // Tapado por otro: saldrá al acercarse.
  }
  return hechos;
}
function ponPin(x, forma) {
  const antes = pines.get(x.id);
  if (antes && antes.forma === forma) { antes.nodo.classList.toggle('elegido', estado.elegido === x.id); return; }
  if (antes) antes.marca.remove();
  const nodo = crea('div', `pin ${forma}-pin`), boton = crea('button');
  boton.type = 'button';
  boton.setAttribute('aria-label', x.nombre ? `${x.nombre}, ${cuantos(x.tours.length)}` : `${x.titulo}, ${precio(x)}`);
  const rotulo = x.nombre || precio(x);
  if (forma === 'foto') { const f = foto(x, 'mini'); f.style.background = 'none'; boton.style.setProperty('--c', x.color); boton.append(f, crea('span', 'rotulo', rotulo)); }
  if (forma === 'texto') boton.textContent = rotulo;
  boton.onclick = (e) => { e.stopPropagation(); x.nombre ? entra(x) : elige(x); };
  nodo.append(boton);
  nodo.classList.toggle('elegido', estado.elegido === x.id);
  nodo.style.zIndex = forma === 'foto' ? 3 : forma === 'texto' ? 2 : 1;
  const marca = new maplibregl.Marker({ element: nodo, anchor: 'center', opacityWhenCovered: '0' }).setLngLat([x.lon, x.lat]).addTo(mapa);
  pines.set(x.id, { marca, nodo, forma });
}
function resalta(id, si) { const p = pines.get(id); if (p) p.nodo.classList.toggle('toca', si); }

// ---------- Pintar ----------
let toursZona = [];
function pinta() {
  const nivel = nivelDe(mapa.getZoom());
  if (nivel !== estado.nivel) { estado.nivel = nivel; document.body.dataset.nivel = nivel; }
  pintaFiltros();
  const tours = encajan(), enZona = tours.filter((t) => t.id === estado.elegido || visible(t));
  const cosas = nivel < 2
    ? LUGARES.filter((l) => l.tours.some((t) => tours.includes(t)))
    : tours;
  const colocadas = cosas.map((x) => ({ x, p: visible(x) || (x.id === estado.elegido && mapa.project([x.lon, x.lat])) })).filter((c) => c.p).sort((a, b) => (b.x.id === estado.elegido) - (a.x.id === estado.elegido) || porPeso(a.x, b.x));
  const hechos = reparte(colocadas), vivos = new Set(hechos.map(([x]) => x.id));
  for (const [id, p] of pines) if (!vivos.has(id)) { p.marca.remove(); pines.delete(id); }
  hechos.forEach(([x, forma]) => ponPin(x, forma));
  toursZona = enZona;
  pintaPanel();
  pintaPortada();
  document.body.style.setProperty('--hoja', (nivel ? ($('ficha').hidden ? $('panel') : $('ficha')).offsetHeight : 0) + 'px');
  $('texto').placeholder = nivel === 0 ? '¿Adónde vas?' : nivel === 1 ? 'Busca en esta zona' : 'Busca en ' + nombreZona();
}
const cercano = () => { const c = mapa.getCenter(); const d = (l) => { let x = Math.abs(l.lon - c.lng) % 360; if (x > 180) x = 360 - x; return Math.hypot(x * Math.cos(c.lat * Math.PI / 180), l.lat - c.lat) - (estado.nivel ? 0 : Math.min(l.tours.length, 10) * 0.3); }; return [...LUGARES].sort((a, b) => d(a) - d(b))[0]; };
function nombreZona() {
  if (estado.nivel === 1) return 'En esta zona';
  if (estado.nivel === 3 && mapa.getLayer('barrio')) { // El nombre del barrio ya viene en el mapa: no hay que pedirlo.
    const m = margen(), cx = (m.left + innerWidth) / 2, cy = (m.top + innerHeight - m.bottom) / 2;
    const f = mapa.querySourceFeatures('mapa', { sourceLayer: 'place', filter: ['match', ['get', 'class'], ['suburb', 'quarter', 'neighbourhood'], true, false] })
      .map((b) => ({ n: b.properties['name:es'] || b.properties.name, p: mapa.project(b.geometry.coordinates) })).filter((b) => b.n)
      .map((b) => ({ ...b, d: Math.hypot(b.p.x - cx, b.p.y - cy) })).sort((a, b) => a.d - b.d)[0];
    if (f && f.d < 220) return f.n; // Si no está claro, la ciudad: mejor que un barrio equivocado.
  }
  return toursZona[0] ? toursZona[0].lugar : cercano().nombre;
}
function pintaPortada() { const l = cercano(); $('lugar').textContent = l.nombre; $('entrar').textContent = l.tours.length === 1 ? 'Ver el tour' : 'Ver ' + cuantos(l.tours.length); $('entrar').onclick = () => entra(l); }
function pintaPanel() {
  if (estado.nivel === 0) return;
  $('zona').textContent = nombreZona();
  $('resumen').textContent = toursZona.length ? cuantos(toursZona.length) + (toursZona.length > 1 ? ', primero los principales' : '') : 'Ningún tour a la vista';
  const clave = toursZona.map((t) => t.id).join() + estado.nivel;
  if ($('lista').dataset.clave === clave) return;
  $('lista').dataset.clave = clave;
  $('lista').replaceChildren(...toursZona.map((t) => {
    const b = crea('button', 'tour'), datos = crea('span');
    b.type = 'button';
    datos.append(crea('b', '', t.titulo), crea('small', '', `${horas(t)}, ${precio(t).replace('Gratis', 'gratis')}`));
    b.append(foto(t, 'mini', 'foto'), datos);
    b.onclick = () => elige(t);
    b.onpointerenter = () => resalta(t.id, true); b.onpointerleave = () => resalta(t.id, false);
    return b;
  }));
  if (!toursZona.length) {
    const v = crea('div', 'vacio', estado.texto || estado.activos.size ? 'Nada encaja aquí con lo que buscas.' : 'Todavía no hay tours en esta zona.');
    const l = cercano(), quita = estado.texto || estado.activos.size, b = crea('button', '', quita ? 'Quitar la búsqueda y los filtros' : 'Ir a ' + l.nombre);
    b.type = 'button'; b.onclick = () => { if (quita) { limpia(); pinta(); } else entra(l); };
    v.append(b); $('lista').append(v);
  }
}
function pintaFiltros() {
  const aqui = TOURS.filter(visible); // Un filtro que dejaría la zona a cero no se ofrece.
  const tocan = FILTROS.filter((f) => f.nivel <= estado.nivel && (estado.activos.has(f.id) || aqui.some(f.pasa))), clave = tocan.map((f) => f.id + estado.activos.has(f.id)).join();
  if ($('filtros').dataset.clave === clave) return;
  $('filtros').dataset.clave = clave;
  const habia = new Map([...$('filtros').children].map((b) => [b.dataset.id, b]));
  $('filtros').replaceChildren(...tocan.map((f) => {
    const b = habia.get(f.id) || crea('button', '', f.nombre);
    b.type = 'button'; b.dataset.id = f.id; b.setAttribute('aria-pressed', estado.activos.has(f.id));
    b.onclick = () => { estado.activos.has(f.id) ? estado.activos.delete(f.id) : estado.activos.add(f.id); pinta(); b.focus(); };
    return b;
  }));
}

// ---------- Moverse ----------
const vuela = (o) => calma ? mapa.jumpTo(o) : mapa.flyTo({ duration: 1800, ...o });
// Viaje largo: un vuelo normal descarga todas las escalas intermedias (varios MB que nadie mira).
// Aquí el globo se acerca, funde y aparece ya en destino.
function aterriza(o) {
  if (calma) return mapa.jumpTo(o);
  const lienzo = mapa.getCanvas(), gira = mapa.getZoom() < 4.2 && o.zoom > 4.2;
  const funde = () => { lienzo.style.opacity = 0; setTimeout(() => { mapa.jumpTo(o); lienzo.style.opacity = 1; }, 180); };
  if (!gira) return funde();
  mapa.easeTo({ center: o.center, zoom: 4, duration: 900 });
  mapa.once('moveend', funde);
}
const lejos = (lon, lat, z) => Math.abs(mapa.getZoom() - z) > 3 || new maplibregl.LngLat(lon, lat).distanceTo(mapa.getCenter()) > 60000;
const hueco = () => estrecho() ? { top: 190, bottom: 260, left: 50, right: 50 } : { top: 150, bottom: 70, left: 440, right: 90 };
function entra(l) {
  $('sugerencias').hidden = true; cierra(false);
  const c = mapa.cameraForBounds(l.caja, { padding: hueco(), maxZoom: 13 });
  aterriza({ center: c.center, zoom: Math.max(c.zoom, 10.2) });
}
function elige(t) {
  estado.elegido = t.id;
  const f = $('ficha'), cuerpo = crea('div', 'cuerpo'), x = crea('button', 'cerrar', '×'), r = crea('button', 'accion', t.eur ? 'Reservar por ' + precio(t) : 'Reservar gratis');
  x.type = r.type = 'button'; x.setAttribute('aria-label', 'Cerrar'); x.onclick = () => cierra(true);
  r.onclick = () => avisa('Aquí seguiría elegir la fecha');
  cuerpo.append(crea('h2', '', t.titulo), crea('p', '', `${t.lugar}. Dura ${horas(t)}${t.hoy ? ' y hay plazas hoy' : ''}.`), r);
  f.replaceChildren(foto(t, 'ficha', 'foto'), cuerpo, x); f.hidden = false;
  x.focus({ preventScroll: true });
  const d = estrecho() ? [0, -innerHeight * 0.17] : [190, 0];
  const z = Math.max(mapa.getZoom(), 14.2);
  if (lejos(t.lon, t.lat, z)) { const k = 360 / (512 * 2 ** z); aterriza({ center: [t.lon - d[0] * k, t.lat + d[1] * k * Math.cos(t.lat * Math.PI / 180)], zoom: z }); }
  else vuela({ center: [t.lon, t.lat], zoom: z, offset: d, duration: 1100 });
}
function cierra(repinta) { if ($('ficha').hidden) return; $('ficha').hidden = true; estado.elegido = null; if (repinta) pinta(); }
function limpia() { estado.activos.clear(); estado.texto = $('texto').value = ''; $('sugerencias').hidden = true; }
function avisa(texto) { $('aviso').textContent = texto; $('aviso').hidden = false; clearTimeout(avisa.t); avisa.t = setTimeout(() => { $('aviso').hidden = true; }, 2600); }
$('alejar').onclick = () => { limpia(); cierra(false); aterriza({ center: [mapa.getCenter().lng, 30], zoom: zoomMundo }); };
$('mas').onclick = () => mapa.zoomIn(); $('menos').onclick = () => mapa.zoomOut();

// ---------- Buscar: siempre dentro de lo que ves, y con salida al resto del mundo ----------
let espera;
$('texto').oninput = (e) => {
  estado.texto = e.target.value;
  const q = llano(estado.texto.trim()), s = $('sugerencias');
  const lugares = q ? LUGARES.filter((l) => llano(l.nombre).includes(q)) : [];
  const tours = q && estado.nivel === 0 ? TOURS.filter((t) => llano(t.titulo).includes(q)).sort(porPeso).slice(0, 4) : [];
  s.replaceChildren(...lugares.slice(0, 4).map((l) => opcion(l.nombre, cuantos(l.tours.length), () => { limpia(); entra(l); })),
    ...tours.map((t) => opcion(t.titulo, t.lugar, () => { limpia(); elige(t); })));
  if (q && estado.nivel === 0 && !s.children.length) s.append(crea('p', '', 'Aún no hay tours de «' + estado.texto.trim() + '».'));
  s.hidden = !s.children.length;
  clearTimeout(espera); espera = setTimeout(pinta, 160);
};
function opcion(a, b, va) { const n = crea('button'); n.type = 'button'; n.append(crea('span', '', a), crea('small', '', b)); n.onclick = va; return n; }
$('busca').onsubmit = (e) => { e.preventDefault(); const p = $('sugerencias').querySelector('button'); if (p) p.click(); $('texto').blur(); };
addEventListener('keydown', (e) => { if (e.key === 'Escape') { $('sugerencias').hidden = true; cierra(true); } });

// ---------- Tema ----------
function ponSimbolo() { // Al acercarse, el globo negro pasa por debajo del logo.
  const z = mapa.getZoom(), v = estado.tema === 'oscuro' || (z > zoomMundo + Math.log2(Math.hypot(innerWidth / 2 - 40, innerHeight / 2 - 40) / radio) && z < 4.3) ? 'oscuro' : 'claro';
  if ($('simbolo').dataset.v !== v) { $('simbolo').dataset.v = v; $('simbolo').src = `globalest-simbolo-fondo-${v}.svg`; }
}
function ponTema() { document.documentElement.dataset.tema = estado.tema; ponSimbolo(); $('tema').textContent = estado.tema === 'claro' ? 'Modo oscuro' : 'Modo claro'; }
$('tema').onclick = () => { estado.tema = estado.tema === 'claro' ? 'oscuro' : 'claro'; ponTema(); mapa.setStyle(estiloMapa(estado.tema)); };
ponTema();

// Mientras el mapa se mueve no se pide nada. Solo se repinta al cruzar de nivel o al parar.
mapa.on('zoom', () => { ponSimbolo(); if (nivelDe(mapa.getZoom()) !== estado.nivel) pinta(); });
mapa.on('moveend', pinta);
mapa.on('move', () => { if (estado.nivel === 0) pintaPortada(); });
mapa.once('idle', () => { if (estado.nivel === 3) pinta(); });
mapa.on('load', () => {
  pinta();
  const a = LUGARES.find((l) => l.nombre === url.get('lugar')); // Para enseñar un estado concreto: ?lugar=Madrid&zoom=14.5&tour=3
  if (a) mapa.jumpTo({ center: [+url.get('lon') || a.lon, +url.get('lat') || a.lat], zoom: +url.get('zoom') || 12 });
  if (url.has('tour')) elige(TOURS[+url.get('tour')]);
});
addEventListener('resize', () => { mapa.resize(); pinta(); });
