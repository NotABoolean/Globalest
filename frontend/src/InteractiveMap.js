import React, { useEffect, useRef } from 'react';
import { Platform, StyleSheet, Text, View } from 'react-native';

const LEAFLET_CSS_URL = 'https://unpkg.com/leaflet@1.9.4/dist/leaflet.css';
// Las claves "SRI" son la huella del archivo. Si alguien lo cambiara en el servidor externo, el
// navegador se negaría a usarlo.
const LEAFLET_CSS_SRI = 'sha256-p4NxAoJBhIIN+hmNHrzRCf9tD/miZyoHS5obTRR9BMY=';
const LEAFLET_JS_URL = 'https://unpkg.com/leaflet@1.9.4/dist/leaflet.js';
const LEAFLET_JS_SRI = 'sha256-20nQCchB9co0qIjJZRGuk2/Z9VM+kNiyxNV1lvTlZBo=';

let leafletLoadPromise = null;

/**
 * Descarga Leaflet, la librería del mapa, la primera vez que hace falta. Guarda la promesa para que
 * varias llamadas compartan una sola descarga.
 */
export function ensureLeafletLoaded() {
  if (typeof window === 'undefined' || typeof document === 'undefined') {
    return Promise.reject(new Error('Leaflet requiere navegador Web.'));
  }
  if (window.L) {
    return Promise.resolve(window.L);
  }
  if (leafletLoadPromise) {
    return leafletLoadPromise;
  }

  leafletLoadPromise = new Promise((resolve, reject) => {
    if (!document.querySelector('link[data-globalest-leaflet="css"]')) {
      const link = document.createElement('link');
      link.rel = 'stylesheet';
      link.href = LEAFLET_CSS_URL;
      link.integrity = LEAFLET_CSS_SRI;
      link.crossOrigin = '';
      link.dataset.globalestLeaflet = 'css';
      document.head.appendChild(link);
    }

    const existingScript = document.querySelector('script[data-globalest-leaflet="js"]');
    if (existingScript) {
      existingScript.addEventListener('load', () => resolve(window.L), { once: true });
      existingScript.addEventListener('error', () => reject(new Error('No se pudo cargar Leaflet.')), {
        once: true,
      });
      return;
    }

    const script = document.createElement('script');
    script.src = LEAFLET_JS_URL;
    script.integrity = LEAFLET_JS_SRI;
    script.crossOrigin = '';
    script.async = true;
    script.dataset.globalestLeaflet = 'js';
    script.onload = () => {
      if (window.L) {
        resolve(window.L);
      } else {
        reject(new Error('Leaflet no se inicializó correctamente.'));
      }
    };
    script.onerror = () => {
      leafletLoadPromise = null;
      reject(new Error('No se pudo descargar Leaflet desde CDN.'));
    };
    document.head.appendChild(script);
  });

  return leafletLoadPromise;
}

/**
 * Mapa con un pin rojo (centro de la búsqueda), un círculo (radio) y un punto por cada tour. Leaflet
 * dibuja por su cuenta, fuera de React, así que el mapa se guarda en "refs" y se actualiza a mano
 * cuando cambian los datos. Solo funciona en el navegador.
 */
export default function InteractiveMap({
  lat,
  lon,
  radiusMeters = 5000,
  tours = [],
  onChangePin,
  onSelectTour,
  height = 320,
}) {
  const containerRef = useRef(null);
  const mapRef = useRef(null);
  const pinMarkerRef = useRef(null);
  const radiusCircleRef = useRef(null);
  const toursLayerRef = useRef(null);
  const onChangePinRef = useRef(onChangePin);
  const onSelectTourRef = useRef(onSelectTour);

  // El mapa se crea una sola vez, pero estas funciones cambian en cada pintado. Guardándolas aquí, el
  // mapa usa siempre la última versión.
  onChangePinRef.current = onChangePin;
  onSelectTourRef.current = onSelectTour;

  const parsedLat = Number(lat);
  const parsedLon = Number(lon);
  // Si lo escrito no es una coordenada válida, se usa el centro de Madrid.
  const validLat = Number.isFinite(parsedLat) && parsedLat >= -90 && parsedLat <= 90 ? parsedLat : 40.416775;
  const validLon = Number.isFinite(parsedLon) && parsedLon >= -180 && parsedLon <= 180 ? parsedLon : -3.70379;
  const parsedRadius = Number(radiusMeters);
  const validRadius = Number.isFinite(parsedRadius) && parsedRadius > 0 ? Math.min(100000, parsedRadius) : 0;

  useEffect(() => {
    if (Platform.OS !== 'web') {
      return undefined;
    }

    // Primer efecto: crea el mapa una sola vez y lo destruye al salir de la pantalla.
    let cancelled = false;
    ensureLeafletLoaded()
      .then((L) => {
        if (cancelled || !containerRef.current || mapRef.current) {
          return;
        }

        const map = L.map(containerRef.current).setView([validLat, validLon], 12);
        L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
          attribution: '&copy; OpenStreetMap',
          maxZoom: 19,
        }).addTo(map);

        const pinIcon = L.divIcon({
          className: 'globalest-search-pin',
          html:
            '<div style="width:20px;height:20px;border-radius:50% 50% 50% 0;transform:rotate(-45deg);background:#dc2626;border:2px solid #ffffff;box-shadow:0 2px 6px rgba(0,0,0,0.45);"></div>',
          iconSize: [20, 20],
          iconAnchor: [10, 20],
        });

        const pin = L.marker([validLat, validLon], {
          icon: pinIcon,
          draggable: true,
        }).addTo(map);

        pin.on('dragend', () => {
          const pos = pin.getLatLng();
          onChangePinRef.current?.(pos.lat.toFixed(6), pos.lng.toFixed(6));
        });

        map.on('click', (e) => {
          onChangePinRef.current?.(e.latlng.lat.toFixed(6), e.latlng.lng.toFixed(6));
        });

        const circle =
          validRadius > 0
            ? L.circle([validLat, validLon], {
                radius: validRadius,
                color: '#2563eb',
                fillColor: '#3b82f6',
                fillOpacity: 0.14,
                weight: 2,
              }).addTo(map)
            : null;

        const toursLayer = L.layerGroup().addTo(map);

        mapRef.current = map;
        pinMarkerRef.current = pin;
        radiusCircleRef.current = circle;
        toursLayerRef.current = toursLayer;

        // Si en ese momento ya se salió de la pantalla, el mapa no existe y no hay nada que ajustar.
        setTimeout(() => mapRef.current === map && map.invalidateSize(), 100);
      })
      .catch(() => {
        // Fallback silencioso si no hay red para OpenStreetMap/CDN
      });

    return () => {
      cancelled = true;
      if (mapRef.current) {
        mapRef.current.remove();
        mapRef.current = null;
        pinMarkerRef.current = null;
        radiusCircleRef.current = null;
        toursLayerRef.current = null;
      }
    };
  }, []);

  useEffect(() => {
    if (Platform.OS !== 'web' || !mapRef.current || !pinMarkerRef.current || !window.L) {
      return;
    }

    const L = window.L;
    // Segundo efecto: mueve el pin y el círculo cuando cambian el punto o el radio.
    pinMarkerRef.current.setLatLng([validLat, validLon]);

    if (validRadius > 0) {
      if (!radiusCircleRef.current) {
        radiusCircleRef.current = L.circle([validLat, validLon], {
          radius: validRadius,
          color: '#2563eb',
          fillColor: '#3b82f6',
          fillOpacity: 0.14,
          weight: 2,
        }).addTo(mapRef.current);
      } else {
        radiusCircleRef.current.setLatLng([validLat, validLon]);
        radiusCircleRef.current.setRadius(validRadius);
      }
    } else if (radiusCircleRef.current) {
      radiusCircleRef.current.remove();
      radiusCircleRef.current = null;
    }

    mapRef.current.panTo([validLat, validLon], { animate: true });
  }, [validLat, validLon, validRadius]);

  useEffect(() => {
    if (Platform.OS !== 'web' || !toursLayerRef.current || !window.L) {
      return;
    }

    const L = window.L;
    const layer = toursLayerRef.current;
    // Tercer efecto: borra los puntos anteriores y pinta los tours nuevos.
    layer.clearLayers();

    for (const item of tours || []) {
      const t = item.tour || item;
      const tLat = Number(t?.latitude);
      const tLon = Number(t?.longitude);
      if (!Number.isFinite(tLat) || !Number.isFinite(tLon)) {
        continue;
      }

      const marker = L.circleMarker([tLat, tLon], {
        radius: t.promoted ? 9 : 7,
        color: '#ffffff',
        weight: 2,
        fillColor: t.promoted ? '#d97706' : '#0f766e',
        fillOpacity: 0.95,
      });

      const authorSuffix = t.authorUsername ? ` (@${t.authorUsername})` : '';
      marker.bindTooltip(`${t.name}${authorSuffix} · ${t.price}€`);
      marker.on('click', () => {
        onSelectTourRef.current?.(t);
      });
      marker.addTo(layer);
    }
  }, [tours]);

  if (Platform.OS !== 'web') {
    return (
      <View style={styles.nativeFallback}>
        <Text style={styles.fallbackText}>
          Mapa interactivo disponible en Web · Pin actual: {validLat.toFixed(6)}, {validLon.toFixed(6)}
        </Text>
      </View>
    );
  }

  return React.createElement(
    'div',
    {
      style: { width: '100%' },
    },
    React.createElement('div', {
      ref: containerRef,
      style: {
        width: '100%',
        height,
        borderRadius: 12,
        overflow: 'hidden',
        border: '1px solid #cbd5e1',
      },
    })
  );
}

const styles = StyleSheet.create({
  nativeFallback: {
    padding: 12,
    borderRadius: 10,
    backgroundColor: '#e2e8f0',
  },
  fallbackText: {
    fontSize: 12,
    color: '#334155',
  },
});
