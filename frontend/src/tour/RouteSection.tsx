import { useEffect, useMemo, useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { Button, IconButton, T } from '../components/ui';
import { tr } from '../i18n';
import MapView, { type MapCamera } from '../map/MapView';
import { colors, radius, useLayout } from '../theme';
import { formatLeg, totalLeg, useWalkingRoute } from '../walkingRoute';

const PLAY_MS = 2800; // tiempo en cada parada al recorrer la ruta solo

type RouteStop = {
  position?: number;
  name: string;
  description?: string | null;
  latitude: number | string;
  longitude: number | string;
};

/**
 * El recorrido: el mapa y la lista de paradas, siempre de acuerdo. "active" es la parada elegida; al
 * cambiarla, el mapa viaja hasta ella y la lista la resalta. "Recorrer" pasa por todas sola.
 */
export default function RouteSection({
  tour,
}: {
  tour: {
    latitude: number | string;
    longitude: number | string;
    stops?: readonly RouteStop[];
  };
}) {
  const { medium } = useLayout();
  // Un tour antiguo puede no tener paradas: se enseña su punto de encuentro.
  const stops = useMemo<readonly RouteStop[]>(
    () =>
      tour.stops?.length
        ? tour.stops
        : [{ name: tr('Punto de encuentro'), latitude: tour.latitude, longitude: tour.longitude }],
    [tour],
  );
  const { legs, error } = useWalkingRoute(stops);
  const [active, setActive] = useState<number | null>(null);
  const [playing, setPlaying] = useState(false);

  const camera = useMemo<MapCamera>(() => {
    const point = (s: RouteStop): [number, number] => [Number(s.latitude), Number(s.longitude)];
    if (active !== null) {
      const [lat, lon] = point(stops[active]);
      return { lat, lon, zoom: 16 };
    }
    return { points: stops.map(point) };
  }, [stops, active]);

  useEffect(() => {
    if (!playing) return undefined;
    const timer = setTimeout(() => {
      if (active === stops.length - 1) {
        setPlaying(false);
        setActive(null); // al acabar, vuelve a verse la ruta entera
      } else {
        setActive(active === null ? 0 : active + 1);
      }
    }, active === null ? 0 : PLAY_MS);
    return () => clearTimeout(timer);
  }, [playing, active, stops.length]);

  /** Elegir una parada a mano detiene el recorrido automático. */
  function choose(index: number | null) {
    setPlaying(false);
    setActive(index);
  }

  const several = stops.length > 1;

  return (
    <View style={{ gap: 18 }}>
      <View style={styles.head}>
        <View style={{ flex: 1 }}>
          <T variant="heading">{several ? tr('El recorrido') : tr('Dónde empieza')}</T>
          {several && (
            <T variant="small" color="soft">
              {legs && tr('{walk} a pie entre paradas', { walk: formatLeg(totalLeg(legs)) })}
              {error && `${error} ${tr('Las líneas rectas solo marcan el orden.')}`}
              {!legs && !error && tr('Calculando el camino a pie…')}
            </T>
          )}
        </View>
        {several && (
          <Button
            small
            kind="quiet"
            icon={playing ? 'pause' : 'play'}
            title={playing ? tr('Parar') : tr('Recorrer')}
            onPress={() => setPlaying(!playing)}
          />
        )}
      </View>

      <View>
        <MapView
          detailed
          stops={stops}
          legs={legs}
          activeStop={active}
          camera={camera}
          onSelectStop={choose}
          style={{ height: medium ? 400 : 320, borderRadius: radius.lg }}
        />
        {several && active !== null && (
          <View style={styles.player}>
            <IconButton name="chevron-left" size={40} label={tr('Parada anterior')} disabled={active === 0} onPress={() => choose(active - 1)} />
            <Pressable style={{ flex: 1, minWidth: 0 }} onPress={() => choose(null)} accessibilityLabel={tr('Ver la ruta entera')}>
              <T variant="small" color="soft" style={{ textAlign: 'center' }}>{tr('Parada {n} de {total}', { n: active + 1, total: stops.length })}</T>
              <T variant="strong" numberOfLines={1} style={{ textAlign: 'center' }}>{stops[active].name}</T>
            </Pressable>
            <IconButton name="chevron-right" size={40} label={tr('Parada siguiente')} disabled={active === stops.length - 1} onPress={() => choose(active + 1)} />
          </View>
        )}
      </View>

      {several && (
        <View>
          {stops.map((stop, i) => (
            <Pressable
              key={stop.position ?? i}
              role="button"
              onPress={() => choose(i === active ? null : i)}
              accessibilityLabel={tr('Parada {n}: {name}. Ver en el mapa', { n: i + 1, name: stop.name })}
              aria-pressed={i === active}
              style={styles.stop}
            >
              <View style={styles.rail}>
                <View style={[styles.number, i === active && { backgroundColor: colors.route }]}>
                  <T variant="strong" color={i === active ? 'white' : 'ink'} style={{ lineHeight: 20 }}>{i + 1}</T>
                </View>
                {i < stops.length - 1 && <View style={styles.line} />}
              </View>
              <View style={styles.stopText}>
                <T variant="strong" style={{ lineHeight: 32 }}>{stop.name}</T>
                {stop.description && <T color="soft">{stop.description}</T>}
                {i < stops.length - 1 && legs && (
                  <T variant="small" color="routeText">{tr('{walk} a pie', { walk: formatLeg(legs[i]) })}</T>
                )}
              </View>
            </Pressable>
          ))}
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  head: { flexDirection: 'row', alignItems: 'center', gap: 16 },
  player: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    marginTop: 12,
    padding: 8,
    borderRadius: radius.full,
    borderWidth: 1,
    borderColor: colors.line,
  },
  stop: { flexDirection: 'row', gap: 16 },
  rail: { alignItems: 'center', width: 34 },
  number: {
    width: 34,
    height: 34,
    borderRadius: 17,
    borderWidth: 4,
    borderColor: colors.route,
    backgroundColor: colors.page,
    alignItems: 'center',
    justifyContent: 'center',
  },
  line: { flex: 1, width: 4, minHeight: 20, backgroundColor: colors.route },
  stopText: { flex: 1, minWidth: 0, paddingBottom: 22, gap: 2 },
});
