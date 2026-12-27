import { useEffect, useRef, useState } from 'react';
import { View, type StyleProp, type ViewStyle } from 'react-native';
import { imageUrl, type TourPin } from '../api';
import { formatPrice } from '../format';
import { tr } from '../i18n';
import { useTheme } from '../theme';
import type { RouteLeg } from '../walkingRoute';
import MapFrame, { type MapMessage, type MapMovedEvent } from './MapFrame';

export type { MapMovedEvent };

export type MapInset = { top: number; right: number; bottom: number; left: number };

export type MapCamera =
  | { lat: number; lon: number; zoom?: number }
  | { points: [number, number][]; maxZoom?: number; closer?: boolean }
  | { world: true };

type MapStop = {
  name?: string | null;
  latitude: number | string;
  longitude: number | string;
};

const NONE: readonly never[] = [];
const NO_INSET: MapInset = { top: 0, right: 0, bottom: 0, left: 0 };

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
}: {
  tours?: readonly TourPin[];
  selectedTourId?: string | null;
  stops?: readonly MapStop[];
  legs?: readonly RouteLeg[] | null;
  activeStop?: number | null;
  editable?: boolean;
  camera?: MapCamera | null;
  inset?: MapInset;
  detailed?: boolean;
  onSelectTour?: (id: string) => void;
  onSelectStop?: (index: number) => void;
  onMoved?: (event: MapMovedEvent) => void;
  onAddStop?: (lat: number, lon: number, index?: number) => void;
  onMoveStop?: (index: number, lat: number, lon: number) => void;
  style?: StyleProp<ViewStyle>;
}) {
  const send = useRef<(message: Record<string, unknown>) => void>(() => {});
  // Veces que el mapa ha terminado de cargar. Si el móvil lo recarga para ahorrar memoria, el número
  // sube y los efectos de abajo le vuelven a enviar todo.
  const [ready, setReady] = useState(0);
  const theme = useTheme();

  useEffect(() => {
    if (ready) send.current({ type: 'theme', name: theme });
  }, [ready, theme]);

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

  function receive(message: MapMessage) {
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
