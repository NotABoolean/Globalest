import { useMemo, useState } from 'react';
import { StyleSheet, View } from 'react-native';
import Animated, { FadeIn, FadeOut, LinearTransition } from 'react-native-reanimated';
import { findPlace, type Place, type TourStopInput } from '../api';
import { Button, Field, IconButton, T } from '../components/ui';
import { tr } from '../i18n';
import MapView, { type MapCamera } from '../map/MapView';
import { colors, radius, useLayout } from '../theme';
import { useToast } from '../toast';
import { formatLeg, totalLeg, useWalkingRoute } from '../walkingRoute';

export type EditableStop = {
  id: number;
  name: string;
  description: string;
  latitude: number;
  longitude: number;
};

export const MAX_STOPS = 20; // el mismo límite que el backend

let nextStopId = 1;

/** Seis decimales equivalen a unos 10 cm: de sobra para una parada. */
const round = (value: number): number => Number(value.toFixed(6));

/**
 * Prepara las paradas para el backend: quita el id interno y pone "Parada 3" a las que no tienen
 * nombre.
 */
export function toStopsPayload(stops: readonly EditableStop[]): TourStopInput[] {
  return stops.map((stop, index) => ({
    name: stop.name.trim() || tr('Parada {n}', { n: index + 1 }),
    description: stop.description.trim() || null,
    latitude: stop.latitude,
    longitude: stop.longitude,
  }));
}

/**
 * Editor de la ruta: el mapa arriba y la lista de paradas debajo.
 *
 * La lista "stops" es la única fuente de verdad: el número de cada parada es su lugar en ella. El
 * mapa y la lista solo piden cambios, y los dos se repintan con el resultado.
 */
export default function RouteEditor({
  stops,
  onChangeStops,
  error,
}: {
  stops: readonly EditableStop[];
  onChangeStops: (stops: EditableStop[]) => void;
  error?: string;
}) {
  const { medium } = useLayout();
  const toast = useToast();
  const [camera, setCamera] = useState<MapCamera>(() =>
    stops.length
      ? { points: stops.map((s) => [s.latitude, s.longitude]) }
      : { lat: 40.416775, lon: -3.70379, zoom: 13 },
  );
  const [where, setWhere] = useState('');
  const [foundPlace, setFoundPlace] = useState<Place | null>(null);
  const [finding, setFinding] = useState(false);
  const [openId, setOpenId] = useState<number | null>(null); // parada con la descripción desplegada
  // Se espera un segundo tras el último cambio: el servidor admite una petición por segundo.
  const { legs, error: routeError, loading } = useWalkingRoute(stops, 1000);
  const active = useMemo(() => {
    const index = stops.findIndex((s) => s.id === openId);
    return index < 0 ? null : index;
  }, [stops, openId]);

  // Insertar en "index" permite tanto añadir al final como desviar un tramo existente al tocar/arrastrar
  // la línea sobre el mapa, respetando siempre el máximo de 20 paradas del backend.
  function addStop(lat: number, lon: number, index = stops.length) {
    if (stops.length >= MAX_STOPS) {
      toast(new Error(tr('Un tour no puede tener más de {n} paradas.', { n: MAX_STOPS })));
      return;
    }
    const stop: EditableStop = {
      id: nextStopId++,
      name: '',
      description: '',
      latitude: round(lat),
      longitude: round(lon),
    };
    onChangeStops([...stops.slice(0, index), stop, ...stops.slice(index)]);
    setOpenId(stop.id);
  }

  function updateStop(index: number, changes: Partial<EditableStop>) {
    onChangeStops(stops.map((stop, i) => (i === index ? { ...stop, ...changes } : stop)));
  }

  // "swapStop" reordena las paradas intercambiando vecinas; el número visible sale del índice en la lista.
  /** Sube o baja una parada un puesto, intercambiándola con su vecina. */
  function swapStop(index: number, step: -1 | 1) {
    const next = [...stops];
    [next[index], next[index + step]] = [next[index + step], next[index]];
    onChangeStops(next);
  }

  async function goToPlace() {
    if (!where.trim()) return;
    setFinding(true);
    try {
      const place = await findPlace(where);
      if (place) {
        setFoundPlace(place);
        setCamera({ lat: place.lat, lon: place.lon, zoom: 14 });
      } else {
        setFoundPlace(null);
        toast(new Error(tr('No encontramos «{name}».', { name: where.trim() })));
      }
    } catch (err) {
      toast(err);
    } finally {
      setFinding(false);
    }
  }

  return (
    <View style={{ gap: 18 }}>
      <View style={{ gap: 4 }}>
        <T variant="heading">{tr('¿Por dónde pasa?')}</T>
        <T color="soft">
          {tr('Toca el mapa para añadir paradas y arrastra un número para moverlo. Toca la línea para meter una parada en medio.')}
        </T>
      </View>

      <View style={{ flexDirection: 'row', gap: 10, alignItems: 'flex-end', flexWrap: 'wrap' }}>
        <Field
          label={tr('Ir a un lugar')}
          value={where}
          onChangeText={setWhere}
          onSubmitEditing={goToPlace}
          placeholder={tr('Ciudad, plaza, monumento…')}
          returnKeyType="search"
          style={{ flex: 1, minWidth: 220, maxWidth: 420 }}
        />
        <Button kind="quiet" title={tr('Ir')} loading={finding} onPress={goToPlace} />
        {foundPlace && (
          <Button
            kind="white"
            icon="plus"
            title={tr('Añadir «{name}»', { name: foundPlace.name })}
            onPress={() => {
              addStop(foundPlace.lat, foundPlace.lon);
              setFoundPlace(null);
            }}
          />
        )}
      </View>

      <MapView
        detailed
        editable
        stops={stops}
        legs={legs}
        activeStop={active}
        camera={camera}
        onAddStop={addStop}
        onMoveStop={(index, lat, lon) => updateStop(index, { latitude: round(lat), longitude: round(lon) })}
        onSelectStop={(index) => setOpenId(stops[index].id)}
        style={[styles.map, { height: medium ? 460 : 380 }, error ? { borderColor: colors.danger } : null]}
      />

      {error ? (
        <T color="danger" accessibilityLiveRegion="polite">{error}</T>
      ) : (
        stops.length > 1 && (
          <T variant="small" color="soft">
            {legs && tr('{n} paradas · {walk} a pie', { n: stops.length, walk: formatLeg(totalLeg(legs)) })}
            {loading && tr('Calculando el camino a pie…')}
            {routeError && `${routeError} ${tr('Las líneas rectas solo marcan el orden.')}`}
          </T>
        )
      )}

      {stops.map((stop, index) => (
        <Animated.View
          key={stop.id}
          entering={FadeIn.duration(200)}
          exiting={FadeOut.duration(120)}
          layout={LinearTransition.duration(220)}
          style={styles.stop}
        >
          <View style={styles.row}>
            <View style={[styles.number, index === active && { backgroundColor: colors.route }]}>
              <T variant="strong" color={index === active ? 'white' : 'ink'} style={{ lineHeight: 20 }}>{index + 1}</T>
            </View>
            <Field
              label={index === 0 ? tr('Punto de encuentro') : tr('Parada {n}', { n: index + 1 })}
              value={stop.name}
              onChangeText={(name) => updateStop(index, { name })}
              onPressIn={() => setOpenId(stop.id)}
              placeholder={tr('Nombre del sitio')}
              maxLength={150}
              style={{ flex: 1, minWidth: 0 }}
            />
          </View>
          {stop.id === openId && (
            <Field
              label={tr('Qué se hace aquí (opcional)')}
              value={stop.description}
              onChangeText={(description) => updateStop(index, { description })}
              maxLength={1000}
            />
          )}
          <View style={styles.actions}>
            <IconButton name="arrow-up" size={40} label={tr('Subir la parada {n}', { n: index + 1 })} disabled={index === 0} onPress={() => swapStop(index, -1)} />
            <IconButton name="arrow-down" size={40} label={tr('Bajar la parada {n}', { n: index + 1 })} disabled={index === stops.length - 1} onPress={() => swapStop(index, 1)} />
            <IconButton
              name="trash-2"
              size={40}
              color={colors.danger}
              back={colors.dangerTint}
              label={tr('Quitar la parada {n}', { n: index + 1 })}
              onPress={() => onChangeStops(stops.filter((s) => s.id !== stop.id))}
            />
          </View>
        </Animated.View>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  map: { borderRadius: radius.lg, borderWidth: 1, borderColor: colors.line },
  stop: {
    gap: 12,
    padding: 14,
    borderRadius: radius.lg,
    borderWidth: 1,
    borderColor: colors.line,
    backgroundColor: colors.surface,
  },
  row: { flexDirection: 'row', alignItems: 'flex-end', gap: 12 },
  number: {
    width: 34,
    height: 34,
    marginBottom: 8,
    borderRadius: 17,
    borderWidth: 4,
    borderColor: colors.route,
    backgroundColor: colors.surface,
    alignItems: 'center',
    justifyContent: 'center',
  },
  actions: { flexDirection: 'row', justifyContent: 'flex-end', gap: 8 },
});
