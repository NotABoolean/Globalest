import React, { useEffect, useRef, useState } from 'react';
import { Platform, Pressable, StyleSheet, Text, View } from 'react-native';
import { ensureLeafletLoaded } from './InteractiveMap';
import { fetchWalkingRoute, formatLeg } from './walkingRoute';

// Espera tras el último cambio antes de pedir la ruta. El servidor admite una petición por segundo.
const ROUTE_DELAY_MS = 1000;

const ATTRIBUTION =
  '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> · ' +
  'Rutas: <a href="https://routing.openstreetmap.de/about.html">OSRM / FOSSGIS</a> · ' +
  '<a href="https://www.openstreetmap.org/fixthemap">Corregir el mapa</a>';

/** Color del número: verde la salida, rojo la llegada y azul las paradas intermedias. */
function stopColor(index, total) {
  if (index === 0) return '#15803d';
  return index === total - 1 ? '#dc2626' : '#2563eb';
}

/**
 * Mapa de una ruta a pie con las paradas numeradas del 1 al X.
 *
 * Sirve para dos cosas: dibujar la ruta al publicar (editable) y enseñarla en la ficha del tour.
 * En modo editable avisa de cada gesto y quien lo usa decide qué hacer:
 *  - clic en el mapa: onAddStop(lat, lon)
 *  - arrastrar un número: onMoveStop(posición, lat, lon)
 *  - arrastrar la línea de la ruta: onAddStop(lat, lon, posición donde insertarla)
 *
 * Por dentro, Leaflet dibuja por su cuenta, fuera de React. Por eso el mapa se crea una vez y cada
 * efecto borra y repinta solo su parte: los números o las líneas.
 */
export default function RouteMap({
  stops,
  editable = false,
  center = [40.416775, -3.70379],
  onAddStop,
  onMoveStop,
  height = 420,
}) {
  const containerRef = useRef(null);
  const [map, setMap] = useState(null);
  const [mapFailed, setMapFailed] = useState(false);
  const [route, setRoute] = useState(null); // { key, legs } o { key, error }

  const points = stops.map((s) => [Number(s.latitude), Number(s.longitude)]);
  // Cambia solo si se mueven los puntos. Así, escribir el nombre de una parada no recalcula la ruta.
  const routeKey = points.map((p) => p.join(',')).join(';');
  // La respuesta de una ruta anterior no sirve para los puntos de ahora.
  const current = route?.key === routeKey ? route : null;

  // El mapa se crea una sola vez; con esta referencia siempre usa los datos del último pintado.
  const latest = useRef({});
  latest.current = { points, onAddStop, onMoveStop };
  const cancelLineDrag = useRef(null);
  const ignoreClicksUntil = useRef(0);

  // 1. Crea el mapa y escucha los clics.
  useEffect(() => {
    if (Platform.OS !== 'web') return undefined;

    let cancelled = false;
    let created = null;
    ensureLeafletLoaded()
      .then((L) => {
        if (cancelled) return;
        created = L.map(containerRef.current, { doubleClickZoom: !editable }).setView(center, 14);
        L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
          attribution: ATTRIBUTION,
          maxZoom: 19,
        }).addTo(created);
        if (latest.current.points.length > 0) {
          created.fitBounds(latest.current.points, { padding: [40, 40], maxZoom: 16, animate: false });
        }
        if (editable) {
          created.on('click', (e) => {
            // detail > 1 es el segundo clic de un doble clic: no debe añadir otra parada.
            if (Date.now() < ignoreClicksUntil.current || e.originalEvent.detail > 1) return;
            const { lat, lng } = e.latlng.wrap();
            latest.current.onAddStop(lat, lng);
          });
        }
        setMap(created);
      })
      .catch(() => {
        if (!cancelled) setMapFailed(true);
      });

    return () => {
      cancelled = true;
      cancelLineDrag.current?.();
      created?.remove();
    };
  }, []);

  // 2. Pinta los números.
  useEffect(() => {
    if (!map) return undefined;
    const L = window.L;
    const layer = L.layerGroup().addTo(map);

    stops.forEach((stop, index) => {
      const marker = L.marker(points[index], {
        icon: L.divIcon({
          className: 'globalest-stop',
          html:
            `<div style="width:28px;height:28px;box-sizing:border-box;border-radius:50%;` +
            `background:${stopColor(index, stops.length)};color:#fff;border:2px solid #fff;` +
            `box-shadow:0 2px 6px rgba(0,0,0,.45);font:700 13px/24px sans-serif;text-align:center">` +
            `${index + 1}</div>`,
          iconSize: [28, 28],
        }),
        draggable: editable,
        title: `${index + 1}. ${stop.name || `Parada ${index + 1}`}`,
      }).addTo(layer);
      // Sin esto, el clic sobre un número llegaría al mapa y añadiría otra parada encima.
      marker.on('click', () => {});
      marker.on('dragend', () => {
        const { lat, lng } = marker.getLatLng().wrap();
        latest.current.onMoveStop(index, lat, lng);
      });
    });

    return () => layer.remove();
  }, [map, stops]);

  // 3. Pide el camino a pie cuando los puntos llevan un momento sin cambiar.
  useEffect(() => {
    if (!map || points.length < 2) return undefined;
    const controller = new AbortController();
    const timer = setTimeout(() => {
      fetchWalkingRoute(points, controller.signal)
        .then((legs) => setRoute({ key: routeKey, legs }))
        .catch((err) => {
          if (!controller.signal.aborted) setRoute({ key: routeKey, error: err.message });
        });
    }, ROUTE_DELAY_MS);
    return () => {
      clearTimeout(timer);
      controller.abort();
    };
  }, [map, routeKey]);

  // 4. Pinta la ruta tramo a tramo. Mientras no hay camino calculado, une las paradas en línea recta.
  useEffect(() => {
    if (!map) return undefined;
    const L = window.L;
    const layer = L.layerGroup().addTo(map);

    for (let i = 0; i < points.length - 1; i++) {
      const leg = current?.legs?.[i];
      const path = [points[i], ...(leg?.path ?? []), points[i + 1]];
      if (leg) {
        L.polyline(path, { color: '#ffffff', weight: 9, interactive: false }).addTo(layer);
        L.polyline(path, { color: '#2563eb', weight: 5, interactive: false }).addTo(layer);
      } else {
        L.polyline(path, {
          color: '#64748b', weight: 3, dashArray: '6 8', interactive: false,
        }).addTo(layer);
      }
      if (editable) {
        // Línea invisible y más ancha: hace fácil agarrar la ruta con el ratón.
        L.polyline(path, { weight: 20, opacity: 0 })
          .addTo(layer)
          .on('mousedown', (e) => startLineDrag(e, i + 1));
      }
    }

    return () => layer.remove();
  }, [map, routeKey, current]);

  /**
   * Modificar la ruta como en Google Maps: se agarra la línea, aparece un punto que sigue al ratón
   * y, al soltarlo, se convierte en una parada nueva entre las dos que unía ese tramo.
   */
  function startLineDrag(event, insertAt) {
    if (event.originalEvent.button !== 0) return;
    event.originalEvent.preventDefault(); // que el arrastre no seleccione texto de la página
    map.dragging.disable(); // que se mueva el punto, no el mapa
    const ghost = window.L.circleMarker(event.latlng, {
      radius: 9, color: '#2563eb', weight: 3, fillColor: '#ffffff', fillOpacity: 1, interactive: false,
    }).addTo(map);
    const follow = (e) => ghost.setLatLng(e.latlng);

    const stop = () => {
      document.removeEventListener('mouseup', drop);
      map.off('mousemove', follow);
      ghost.remove();
      map.dragging.enable();
      cancelLineDrag.current = null;
    };
    const drop = () => {
      const { lat, lng } = ghost.getLatLng().wrap();
      stop();
      // Al soltar, el navegador manda además un clic: hay que ignorarlo para no añadir dos paradas.
      ignoreClicksUntil.current = Date.now() + 100;
      latest.current.onAddStop(lat, lng, insertAt);
    };

    map.on('mousemove', follow);
    document.addEventListener('mouseup', drop);
    cancelLineDrag.current = stop;
  }

  function addAtCenter() {
    const { lat, lng } = map.getCenter().wrap();
    onAddStop(lat, lng);
  }

  if (Platform.OS !== 'web') {
    return <Text style={styles.note}>El mapa de la ruta está disponible en la versión web.</Text>;
  }

  const legs = current?.legs;
  const total = legs?.reduce(
    (sum, leg) => ({ distance: sum.distance + leg.distance, duration: sum.duration + leg.duration }),
    { distance: 0, duration: 0 }
  );

  return (
    <View style={styles.wrapper}>
      {React.createElement('div', {
        ref: containerRef,
        style: {
          width: '100%',
          height,
          borderRadius: 12,
          overflow: 'hidden',
          border: '1px solid #cbd5e1',
          // Encierra las capas de Leaflet para que no tapen el resto de la página.
          isolation: 'isolate',
          cursor: editable ? 'crosshair' : undefined,
        },
      })}
      {mapFailed && (
        <Text style={styles.error}>No se pudo cargar el mapa. Revisa tu conexión y recarga la página.</Text>
      )}
      {editable && map && (
        <Pressable style={styles.addBtn} onPress={addAtCenter}>
          <Text style={styles.addBtnText}>+ Añadir parada en el centro del mapa</Text>
        </Pressable>
      )}
      {map && points.length > 1 && !current && <Text style={styles.note}>Calculando la ruta a pie…</Text>}
      {current?.error && (
        <Text style={styles.error}>{current.error} Se muestran líneas rectas.</Text>
      )}
      {legs && (
        <View style={styles.summary}>
          <Text style={styles.total}>Ruta a pie: {formatLeg(total)}</Text>
          {legs.length > 1 &&
            legs.map((leg, i) => (
              <Text key={i} style={styles.leg}>
                {i + 1} → {i + 2}: {formatLeg(leg)}
              </Text>
            ))}
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  wrapper: { gap: 8 },
  note: { fontSize: 13, color: '#64748b' },
  error: { fontSize: 13, color: '#991b1b' },
  addBtn: {
    alignSelf: 'flex-start',
    backgroundColor: '#2563eb',
    paddingHorizontal: 12,
    paddingVertical: 8,
    borderRadius: 8,
  },
  addBtnText: { color: '#ffffff', fontSize: 13, fontWeight: '600' },
  summary: { flexDirection: 'row', flexWrap: 'wrap', alignItems: 'center', gap: 6 },
  total: { fontSize: 14, fontWeight: '700', color: '#0f172a', marginRight: 6 },
  leg: {
    fontSize: 12,
    color: '#334155',
    backgroundColor: '#e2e8f0',
    paddingHorizontal: 8,
    paddingVertical: 2,
    borderRadius: 999,
  },
});
