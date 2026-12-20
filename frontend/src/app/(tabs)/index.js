import { useFocusEffect, useIsFocused, useLocalSearchParams } from 'expo-router';
import { useCallback, useEffect, useRef, useState } from 'react';
import { Platform, RefreshControl, ScrollView, StyleSheet, View } from 'react-native';
import Animated, { FadeIn, FadeInDown, FadeInUp, FadeOut } from 'react-native-reanimated';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { findPlace, getNearbyTours, getTourHistory, searchTours } from '../../api';
import Logo from '../../components/Logo';
import SearchBar from '../../components/SearchBar';
import { CardSkeleton } from '../../components/Skeleton';
import StatusScrim, { usePast } from '../../components/StatusScrim';
import TourCard from '../../components/TourCard';
import { Button, Chip, Empty, LoadError, T } from '../../components/ui';
import { capitalize, plural } from '../../format';
import MapView from '../../map/MapView';
import { colors, MAX_WIDTH, radius, shadow, useLayout } from '../../theme';
import { useToast } from '../../toast';
import { rememberTours } from '../../tourCache';


const NO_TOURS = [];

/** Todo el mundo, sin texto ni categoría. "area" es null o { name, lat, lon, radiusMeters }. */
const START = { area: null, text: '', category: '' };

/**
 * Explorar: el buscador, los tours en tarjetas y los mismos tours en el mapa.
 *
 * "search" es lo que se está buscando. Cuando cambia, un solo efecto pide los tours. Así, el buscador,
 * las categorías y el mapa no necesitan saber unos de otros: solo cambian "search".
 */
export default function Explore() {
  const { wide, medium, gutter, width, height } = useLayout();
  const insets = useSafeAreaInsets();
  const toast = useToast();
  const focused = useIsFocused();
  const [heroHeight, setHeroHeight] = useState(0);
  const { past, onScroll } = usePast(heroHeight - insets.top);
  const { guia } = useLocalSearchParams();

  // Al pulsar el nombre de un guía en una ficha se llega aquí con ?guia=usuario.
  const [search, setSearch] = useState(START);
  const [guide, setGuide] = useState(null);
  if (guia && guia !== guide) {
    setGuide(guia);
    setSearch({ ...START, text: `@${guia}` });
  }

  const [result, setResult] = useState(null); // { search, tours } de la última respuesta
  const [failed, setFailed] = useState(false);
  const [reload, setReload] = useState(0);
  const [finding, setFinding] = useState(false); // buscando el lugar escrito en "Dónde"
  const [categories, setCategories] = useState([]);
  const [history, setHistory] = useState([]);
  const [selectedId, setSelectedId] = useState(null); // tour elegido en el mapa
  const [hoveredId, setHoveredId] = useState(null); // tarjeta que tiene el ratón encima
  const [mapOpen, setMapOpen] = useState(false); // solo en móvil: el mapa tapa la lista
  const [movedArea, setMovedArea] = useState(null); // zona del mapa a la que se ha ido el usuario
  const [camera, setCamera] = useState(null);
  const keepCamera = useRef(false);

  const tours = result?.tours ?? NO_TOURS;
  const loading = finding || (result?.search !== search && !failed);

  useEffect(() => {
    let current = true; // si llega una búsqueda más nueva, esta respuesta se ignora
    const { area, text, category } = search;
    (area ? getNearbyTours({ ...area, q: text, category }) : searchTours({ q: text, category }))
      .then((found) => {
        if (!current) return;
        rememberTours(found);
        setResult({ search, tours: found });
        setFailed(false);
        setSelectedId(null);
        setMovedArea(null);
        if (!category) setCategories(topCategories(found));
        // Si se ha buscado "en esta zona", el mapa ya está donde quiere el usuario.
        if (!keepCamera.current) {
          if (found.length) setCamera({ points: found.map((t) => [Number(t.latitude), Number(t.longitude)]) });
          else if (area) setCamera({ lat: area.lat, lon: area.lon, zoom: 11 });
        }
        keepCamera.current = false;
      })
      .catch((err) => {
        if (!current) return;
        setFailed(true);
        toast(err);
      });
    return () => {
      current = false;
    };
  }, [search, reload, toast]);

  // El historial cambia cada vez que vuelves de una ficha.
  useFocusEffect(
    useCallback(() => {
      getTourHistory().then(
        (seen) => {
          rememberTours(seen);
          setHistory(seen);
        },
        () => {} // es un extra: si falla, simplemente no se enseña
      );
    }, [])
  );

  function changeSearch(next) {
    setFailed(false);
    setSearch(next);
  }

  function retry() {
    setFailed(false);
    setReload((n) => n + 1);
  }

  async function runSearch({ where, what }) {
    if (!where) {
      changeSearch({ ...START, text: what });
      return;
    }
    setFinding(true);
    try {
      const area = where === search.area?.name ? search.area : await findPlace(where);
      if (area) changeSearch({ area, text: what, category: '' });
      else toast(new Error(`No encontramos «${where}». Prueba con otra ciudad o revisa cómo está escrita.`));
    } catch (err) {
      toast(err);
    } finally {
      setFinding(false);
    }
  }

  function showTour(tour) {
    setSelectedId(tour.id);
    setCamera({ lat: Number(tour.latitude), lon: Number(tour.longitude), zoom: 12 });
  }

  /** Abre o cierra el mapa del móvil. Los tours de todo el mundo no caben: se empieza por el primero. */
  function toggleMap() {
    if (!mapOpen && !search.area && !selectedId && tours.length) showTour(tours[0]);
    setMapOpen(!mapOpen);
  }

  function searchHere() {
    keepCamera.current = true;
    changeSearch({ ...search, area: { ...movedArea, name: 'Esta zona' } });
  }

  const columns = medium ? 2 : 1;
  const contentWidth = Math.min(width - gutter * 2, MAX_WIDTH);
  const mapProps = { tours, camera, onMoved: setMovedArea, onSelectTour: setSelectedId };
  const searchHereButton = movedArea && (
    <Animated.View
      entering={FadeInUp.duration(200)}
      exiting={FadeOut.duration(120)}
      style={[styles.searchHere, !wide && { top: insets.top + 16 }]}
    >
      <Button
        small
        kind="white"
        icon="refresh-cw"
        title="Buscar en esta zona"
        loading={loading}
        onPress={searchHere}
        style={styles.floating}
      />
    </Animated.View>
  );
  const chosen = tours.find((t) => t.id === selectedId);

  return (
    <View style={{ flex: 1, backgroundColor: colors.white }}>
      <ScrollView
        keyboardShouldPersistTaps="handled"
        onScroll={onScroll}
        scrollEventThrottle={32}
        refreshControl={<RefreshControl refreshing={false} onRefresh={retry} />}
      >
        {/* La franja gris: el buscador manda y los filtros van justo debajo. Sin titulares: la foto
            de cada tour es lo que vende. */}
        <View
          style={[styles.hero, { paddingTop: wide ? 4 : insets.top + 16 }]}
          onLayout={(e) => setHeroHeight(e.nativeEvent.layout.height)}
        >
          <View style={[styles.inner, { paddingHorizontal: gutter, gap: 20, alignItems: medium ? 'center' : 'stretch' }]}>
            {!wide && <Logo />}
            {/* "key" vacía o rellena el buscador cuando la búsqueda cambia desde otro sitio. */}
            <SearchBar
              key={`${search.area?.name ?? ''}|${search.text}`}
              place={search.area?.name ?? ''}
              text={search.text}
              loading={loading}
              onSearch={runSearch}
            />
            {categories.length > 0 && (
              <ScrollView
                horizontal
                showsHorizontalScrollIndicator={false}
                style={{ marginHorizontal: -gutter, alignSelf: 'stretch', flexGrow: 0 }}
                contentContainerStyle={[
                  { gap: 8, paddingHorizontal: gutter, paddingVertical: 2 },
                  medium && { flexGrow: 1, justifyContent: 'center' },
                ]}
              >
                {['', ...categories].map((name) => (
                  <Chip
                    key={name}
                    label={name ? capitalize(name) : 'Todo'}
                    selected={search.category === name}
                    onPress={() => changeSearch({ ...search, category: name })}
                  />
                ))}
              </ScrollView>
            )}
          </View>
        </View>

        <View style={[styles.inner, { paddingHorizontal: gutter, paddingVertical: 32, gap: 24 }]}>
          <View style={{ flexDirection: 'row', gap: 32, alignItems: 'flex-start' }}>
            <View style={{ flex: 1, minWidth: 0, gap: 20 }}>
              {!(failed && !result) && (
                // Es el título de la pantalla: sin cabecera con texto, este es el h1.
                <T variant="heading" aria-level={1} accessibilityLiveRegion="polite">{resultTitle(result)}</T>
              )}

              {!result && !failed && (
                <Grid columns={columns}>
                  {[1, 2, 3, 4].map((n) => <CardSkeleton key={n} />)}
                </Grid>
              )}

              {!result && failed && (
                <LoadError onRetry={retry} />
              )}

              {result?.tours.length === 0 && (
                <Empty
                  icon="map"
                  title="Aquí todavía no hay tours"
                  text="Prueba con otra palabra, quita la categoría o busca en todo el mundo."
                  action={<Button title="Ver todos los tours" onPress={() => changeSearch({ ...START })} />}
                />
              )}

              {tours.length > 0 && (
                <View style={{ opacity: loading ? 0.5 : 1 }}>
                  <Grid columns={columns}>
                    {tours.map((tour, i) => (
                      <Animated.View
                        key={tour.id}
                        entering={FadeInDown.duration(320).delay(Math.min(i, 8) * 45)}
                      >
                        <TourCard
                          tour={tour}
                          onHover={wide ? setHoveredId : undefined}
                          highlighted={wide && selectedId === tour.id}
                        />
                      </Animated.View>
                    ))}
                  </Grid>
                </View>
              )}
            </View>

            {wide && (
              <View style={[styles.sideMap, { width: contentWidth * 0.42, height: height - 116 }]}>
                <MapView {...mapProps} selectedTourId={hoveredId ?? selectedId} style={StyleSheet.absoluteFill} />
                {searchHereButton}
                {chosen && (
                  <Animated.View key={chosen.id} entering={FadeInDown.duration(200)} style={styles.selectedCard}>
                    <TourCard row tour={chosen} />
                  </Animated.View>
                )}
              </View>
            )}
          </View>

          {history.length > 0 && (
            <View style={{ gap: 8, marginTop: 16 }}>
              <T variant="heading">Vistos hace poco</T>
              <ScrollView
                horizontal
                showsHorizontalScrollIndicator={false}
                style={{ marginHorizontal: -gutter }}
                contentContainerStyle={{ gap: 16, paddingHorizontal: gutter, paddingVertical: 10 }}
              >
                {history.map((tour) => (
                  <View key={tour.id} style={{ width: 320 }}>
                    <TourCard row tour={tour} />
                  </View>
                ))}
              </ScrollView>
            </View>
          )}
        </View>
      </ScrollView>

      {focused && !wide && <StatusScrim past={past || mapOpen} />}

      {!wide && mapOpen && (
        <Animated.View
          entering={FadeIn.duration(180)}
          exiting={FadeOut.duration(150)}
          style={StyleSheet.absoluteFill}
        >
          <MapView {...mapProps} selectedTourId={selectedId} style={{ flex: 1 }} />
          {searchHereButton}
          <Carousel tours={tours} selectedId={selectedId} onSelect={showTour} />
        </Animated.View>
      )}
      {!wide && (mapOpen || tours.length > 0) && (
        <View style={[styles.toggle, mapOpen && tours.length > 0 && { bottom: 156 }]}>
          <Button
            small
            icon={mapOpen ? 'list' : 'map'}
            title={mapOpen ? 'Lista' : 'Mapa'}
            onPress={toggleMap}
            style={styles.floating}
          />
        </View>
      )}
    </View>
  );
}

/** Reparte sus hijos en columnas iguales. */
function Grid({ columns, children }) {
  return (
    <View style={{ flexDirection: 'row', flexWrap: 'wrap', marginHorizontal: -10, rowGap: 32 }}>
      {children.map((child) => (
        <View key={child.key} style={{ width: `${100 / columns}%`, paddingHorizontal: 10 }}>
          {child}
        </View>
      ))}
    </View>
  );
}

/**
 * En el móvil, tarjetas que se pasan con el dedo sobre el mapa. Pasar a una mueve el mapa a ese tour,
 * y pulsar un precio del mapa trae su tarjeta.
 */
function Carousel({ tours, selectedId, onSelect }) {
  const { width } = useLayout();
  const scroll = useRef(null);
  const shown = useRef(null); // el tour que está centrado ahora
  const settle = useRef(null);
  const step = Math.min(width - 40, 360) + 12;

  useEffect(() => {
    const index = tours.findIndex((t) => t.id === selectedId);
    if (index >= 0 && shown.current !== selectedId) {
      shown.current = selectedId;
      scroll.current?.scrollTo({ x: index * step, animated: true });
    }
  }, [selectedId, tours, step]);

  useEffect(() => () => clearTimeout(settle.current), []);

  function onScroll(event) {
    const { x } = event.nativeEvent.contentOffset;
    clearTimeout(settle.current);
    // La web no avisa de que el carrusel se ha parado, así que se espera a que deje de moverse.
    settle.current = setTimeout(() => {
      const tour = tours[Math.round(x / step)];
      if (!tour || shown.current === tour.id) return;
      shown.current = tour.id;
      onSelect(tour);
    }, 140);
  }

  return (
    <ScrollView
      ref={scroll}
      horizontal
      showsHorizontalScrollIndicator={false}
      snapToInterval={step}
      decelerationRate="fast"
      onScroll={onScroll}
      scrollEventThrottle={32}
      style={styles.carousel}
      contentContainerStyle={{ gap: 12, paddingHorizontal: 20, paddingVertical: 14 }}
    >
      {tours.map((tour) => (
        <View key={tour.id} style={{ width: step - 12 }}>
          <TourCard row tour={tour} />
        </View>
      ))}
    </ScrollView>
  );
}

/** Las doce categorías más repetidas en los resultados. */
function topCategories(tours) {
  const counts = new Map();
  for (const tour of tours) {
    for (const name of tour.categories ?? []) counts.set(name, (counts.get(name) ?? 0) + 1);
  }
  return [...counts]
    .sort((a, b) => b[1] - a[1])
    .slice(0, 12)
    .map(([name]) => name);
}

/** "8 tours en Madrid", "20 tours en todo el mundo", "3 tours en Kioto para «té»"... */
function resultTitle(result) {
  if (!result) return 'Buscando tours…';
  const { area, text } = result.search;
  let place = 'en todo el mundo';
  if (area) place = area.name === 'Esta zona' ? 'en esta zona' : `en ${area.name}`;
  return `${plural(result.tours.length, 'tour')} ${place}${text ? ` para «${text}»` : ''}`;
}

const styles = StyleSheet.create({
  hero: {
    backgroundColor: colors.mist,
    paddingBottom: 24,
    borderBottomWidth: 1,
    borderBottomColor: '#EBEBEB',
  },
  inner: { width: '100%', maxWidth: MAX_WIDTH + 64, alignSelf: 'center' },
  // "sticky": el mapa se queda a la vista mientras la lista se desplaza. Solo existe en la web, y
  // esta columna solo se enseña en pantallas anchas.
  sideMap: {
    position: Platform.OS === 'web' ? 'sticky' : 'relative',
    top: 24,
    borderRadius: radius.lg,
    overflow: 'hidden',
    backgroundColor: colors.mist,
  },
  searchHere: {
    position: 'absolute',
    top: 16,
    left: 0,
    right: 0,
    alignItems: 'center',
    pointerEvents: 'box-none',
  },
  floating: { borderRadius: radius.full, ...shadow },
  selectedCard: { position: 'absolute', left: 16, right: 16, bottom: 28 },
  carousel: { position: 'absolute', left: 0, right: 0, bottom: 10, flexGrow: 0 },
  toggle: {
    position: 'absolute',
    left: 0,
    right: 0,
    bottom: 20,
    alignItems: 'center',
    pointerEvents: 'box-none',
  },
});
