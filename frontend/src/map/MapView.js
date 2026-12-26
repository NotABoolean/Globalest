import { useEffect, useRef, useState } from 'react';
import { View } from 'react-native';
import { imageUrl } from '../api';
import { formatPrice } from '../format';
import { tr } from '../i18n';
import MapFrame from './MapFrame';

const NONE = [];
const NO_INSET = { top: 0, right: 0, bottom: 0, left: 0 };

/**
 * El mapa de toda la aplicación. Enseña tours (pines), una ruta (paradas numeradas) o las dos cosas.
 * Los tours van de más a menos importante: los primeros salen con foto.
 *
 * "camera" dice dónde mirar: { lat, lon, zoom }, { points: [[lat, lon], ...] } o { world: true }. El mapa
 * se mueve cada vez que recibe un objeto "camera" nuevo, así que hay que crearlo solo cuando de verdad
 * quieras mover. "inset" es lo que tapan otras piezas por cada lado, para no esconder pines debajo.
 * "detailed" descarga todas las calles: es para rutas y no puede cambiar después.
 *
 * Avisa con onSelectTour(id), onSelectStop(i), onMoved({ level, box, place, front }) y, si es
 * "editable", con onAddStop(lat, lon, posición) y onMoveStop(i, lat, lon).
 */
export default function MapView({
  tours = NONE,
  selectedTourId = null,
  stops = NONE,
  legs = null,
  activeStop = null,
  editable = false,
  camera,
  inset = NO_INSET,
  detailed = false,
  onSelectTour,
  onSelectStop,
  onMoved,
  onAddStop,
  onMoveStop,
  style,
}) {
  const send = useRef(() => {});
  // Veces que el mapa ha terminado de cargar. Si el móvil lo recarga para ahorrar memoria, el número
  // sube y los efectos de abajo le vuelven a enviar todo.
  const [ready, setReady] = useState(0);

  useEffect(() => {
    if (ready) send.current({ type: 'inset', inset });
  }, [ready, inset]);

  useEffect(() => {
    if (!ready) return;
    send.current({
      type: 'tours',
      tours: tours.map((t) => ({
        id: t.id,
        name: t.name,
        label: formatPrice(t.price),
        lat: Number(t.latitude),
        lon: Number(t.longitude),
        photo: imageUrl(t.imageUrls?.[0], 'mini') ?? null,
      })),
    });
  }, [ready, tours]);

  useEffect(() => {
    if (ready) send.current({ type: 'select', id: selectedTourId });
  }, [ready, selectedTourId]);

  useEffect(() => {
    if (!ready) return;
    send.current({
      type: 'stops',
      edit: editable,
      active: activeStop,
      legs: legs?.map((leg) => leg.path) ?? null,
      stops: stops.map((s, i) => ({
        name: s.name || tr('Parada {n}', { n: i + 1 }),
        lat: Number(s.latitude),
        lon: Number(s.longitude),
      })),
    });
  }, [ready, stops, legs, activeStop, editable]);

  useEffect(() => {
    if (ready && camera) send.current({ type: 'camera', ...camera });
  }, [ready, camera]);

  function receive(message) {
    switch (message.type) {
      case 'ready':
        return setReady((n) => n + 1);
      case 'tour':
        return onSelectTour?.(message.id);
      case 'stop':
        return onSelectStop?.(message.index);
      case 'moved':
        return onMoved?.(message);
      case 'addStop':
        return onAddStop?.(message.lat, message.lon, message.index);
      case 'moveStop':
        return onMoveStop?.(message.index, message.lat, message.lon);
      default:
        return undefined;
    }
  }

  return (
    <View style={[{ overflow: 'hidden' }, style]}>
      <MapFrame detailed={detailed} sendRef={send} onMessage={receive} />
    </View>
  );
}
