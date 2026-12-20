import { useEffect, useRef, useState } from 'react';
import { View } from 'react-native';
import { formatPrice } from '../format';
import MapFrame from './MapFrame';

const NONE = [];

/**
 * El mapa de toda la aplicación. Enseña tours (precios), una ruta (paradas numeradas) o las dos cosas.
 *
 * "camera" dice dónde mirar: { lat, lon, zoom } o { points: [[lat, lon], ...] }. El mapa se mueve cada
 * vez que recibe un objeto "camera" nuevo, así que hay que crearlo solo cuando de verdad quieras mover.
 *
 * Avisa con onSelectTour(id), onSelectStop(i), onMoved({ lat, lon, radiusMeters }) y, si es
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
    if (!ready) return;
    send.current({
      type: 'tours',
      selectedId: selectedTourId,
      tours: tours.map((t) => ({
        id: t.id,
        name: t.name,
        label: formatPrice(t.price),
        lat: Number(t.latitude),
        lon: Number(t.longitude),
      })),
    });
  }, [ready, tours, selectedTourId]);

  useEffect(() => {
    if (!ready) return;
    send.current({
      type: 'stops',
      edit: editable,
      active: activeStop,
      legs: legs?.map((leg) => leg.path) ?? null,
      stops: stops.map((s, i) => ({
        name: s.name || `Parada ${i + 1}`,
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
      <MapFrame sendRef={send} onMessage={receive} />
    </View>
  );
}
