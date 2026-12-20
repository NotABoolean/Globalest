import { useMemo, useState } from 'react';
import { StyleSheet, View } from 'react-native';
import Animated, { FadeIn, FadeOut, LinearTransition } from 'react-native-reanimated';
import { Button, Field, IconButton, T } from '../components/ui';
import MapView from '../map/MapView';
import { findPlace } from '../places';
import { colors, radius, useLayout } from '../theme';
import { useToast } from '../toast';
import { formatLeg, totalLeg, useWalkingRoute } from '../walkingRoute';

export const MAX_STOPS = 20; // el mismo límite que el backend

let nextStopId = 1;

/** Seis decimales equivalen a unos 10 cm: de sobra para una parada. */
const round = (value) => Number(value.toFixed(6));

/**
 * Prepara las paradas para el backend: quita el id interno y pone "Parada 3" a las que no tienen
 * nombre.
 */
export function toStopsPayload(stops) {
  return stops.map((stop, index) => ({
    name: stop.name.trim() || `Parada ${index + 1}`,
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
export default function RouteEditor({ stops, onChangeStops, error }) {
  const { medium } = useLayout();
  const toast = useToast();
  const [camera, setCamera] = useState(() =>
    stops.length
      ? { points: stops.map((s) => [s.latitude, s.longitude]) }
      : { lat: 40.416775, lon: -3.70379, zoom: 13 }
  );
  const [where, setWhere] = useState('');
  const [finding, setFinding] = useState(false);
  const [openId, setOpenId] = useState(null); // parada con la descripción desplegada
  // Se espera un segundo tras el último cambio: el servidor admite una petición por segundo.
  const { legs, error: routeError, loading } = useWalkingRoute(stops, 1000);
  const active = useMemo(() => {
    const index = stops.findIndex((s) => s.id === openId);
    return index < 0 ? null : index;
  }, [stops, openId]);

  function addStop(lat, lon, index = stops.length) {
    if (stops.length >= MAX_STOPS) {
      toast(new Error(`Un tour no puede tener más de ${MAX_STOPS} paradas.`));
      return;
    }
    const stop = { id: nextStopId++, name: '', description: '', latitude: round(lat), longitude: round(lon) };
    onChangeStops([...stops.slice(0, index), stop, ...stops.slice(index)]);
    setOpenId(stop.id);
  }

  function updateStop(index, changes) {
    onChangeStops(stops.map((stop, i) => (i === index ? { ...stop, ...changes } : stop)));
  }

  /** Sube o baja una parada un puesto, intercambiándola con su vecina. */
  function swapStop(index, step) {
    const next = [...stops];
    [next[index], next[index + step]] = [next[index + step], next[index]];
    onChangeStops(next);
  }

  async function goToPlace() {
    if (!where.trim()) return;
    setFinding(true);
    try {
      const place = await findPlace(where);
      if (place) setCamera({ lat: place.lat, lon: place.lon, zoom: 14 });
      else toast(new Error(`No encontramos «${where.trim()}».`));
    } catch (err) {
      toast(err);
    } finally {
      setFinding(false);
    }
  }

  return (
    <View style={{ gap: 18 }}>
      <View style={{ gap: 4 }}>
        <T variant="heading">¿Por dónde pasa?</T>
        <T color="soft">
          Toca el mapa para añadir paradas y arrastra un número para moverlo. Toca la línea para meter
          una parada en medio.
        </T>
      </View>

      <View style={{ flexDirection: 'row', gap: 10, alignItems: 'flex-end' }}>
        <Field
          label="Ir a un lugar"
          value={where}
          onChangeText={setWhere}
          onSubmitEditing={goToPlace}
          placeholder="Ciudad, plaza, monumento…"
          returnKeyType="search"
          style={{ flex: 1, maxWidth: 420 }}
        />
        <Button kind="quiet" title="Ir" loading={finding} onPress={goToPlace} />
      </View>

      <MapView
        editable
        stops={stops}
        legs={legs}
        activeStop={active}
        camera={camera}
        onAddStop={addStop}
        onMoveStop={(index, lat, lon) => updateStop(index, { latitude: round(lat), longitude: round(lon) })}
        onSelectStop={(index) => setOpenId(stops[index].id)}
        style={[styles.map, { height: medium ? 460 : 380 }, error && { borderColor: colors.danger }]}
      />

      {error ? (
        <T color="danger" accessibilityLiveRegion="polite">{error}</T>
      ) : (
        stops.length > 1 && (
          <T variant="small" color="soft">
            {legs && `${stops.length} paradas · ${formatLeg(totalLeg(legs))} a pie`}
            {loading && 'Calculando el camino a pie…'}
            {routeError && `${routeError} Las líneas rectas solo marcan el orden.`}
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
              <T variant="strong" style={{ lineHeight: 20 }}>{index + 1}</T>
            </View>
            <Field
              label={index === 0 ? 'Punto de encuentro' : `Parada ${index + 1}`}
              value={stop.name}
              onChangeText={(name) => updateStop(index, { name })}
              onPressIn={() => setOpenId(stop.id)}
              placeholder="Nombre del sitio"
              maxLength={150}
              style={{ flex: 1, minWidth: 0 }}
            />
          </View>
          {stop.id === openId && (
            <Field
              label="Qué se hace aquí (opcional)"
              value={stop.description}
              onChangeText={(description) => updateStop(index, { description })}
              maxLength={1000}
            />
          )}
          <View style={styles.actions}>
            <IconButton name="arrow-up" size={40} label={`Subir la parada ${index + 1}`} disabled={index === 0} onPress={() => swapStop(index, -1)} />
            <IconButton name="arrow-down" size={40} label={`Bajar la parada ${index + 1}`} disabled={index === stops.length - 1} onPress={() => swapStop(index, 1)} />
            <IconButton
              name="trash-2"
              size={40}
              color={colors.danger}
              back={colors.dangerTint}
              label={`Quitar la parada ${index + 1}`}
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
    backgroundColor: colors.white,
  },
  row: { flexDirection: 'row', alignItems: 'flex-end', gap: 12 },
  number: {
    width: 34,
    height: 34,
    marginBottom: 8,
    borderRadius: 17,
    borderWidth: 4,
    borderColor: colors.route,
    backgroundColor: colors.white,
    alignItems: 'center',
    justifyContent: 'center',
  },
  actions: { flexDirection: 'row', justifyContent: 'flex-end', gap: 8 },
});
