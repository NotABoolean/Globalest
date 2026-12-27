import { useFocusEffect, useIsFocused, useLocalSearchParams } from 'expo-router';
import { useCallback, useEffect, useMemo, useRef, useState, type ComponentRef } from 'react';
import {
  FlatList,
  Pressable,
  ScrollView,
  StyleSheet,
  View,
  type LayoutChangeEvent,
  type NativeScrollEvent,
  type NativeSyntheticEvent,
} from 'react-native';
import Animated, { FadeIn, FadeInLeft } from 'react-native-reanimated';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { findPlace, getTourHistory, type Tour, type TourPin } from '../../api';
import Logo from '../../components/Logo';
import MapSearch from '../../components/MapSearch';
import MobileTourSheet, { COLLAPSED_HEIGHT, PEEK_HEIGHT, SHEET_MODES } from '../../components/MobileTourSheet';
import type { SheetMode } from '../../components/sheetSnap';
import { Skeleton } from '../../components/Skeleton';
import StatusScrim from '../../components/StatusScrim';
import TourCard from '../../components/TourCard';
import { Button, Chip, IconButton, LoadError, T } from '../../components/ui';
import { onExploreReset } from '../../exploreReset';
import { categoryName, plural } from '../../format';
import { tr } from '../../i18n';
import { inBox, placeCorners, WORLD } from '../../map/box';
import MapView, { type MapCamera, type MapMovedEvent } from '../../map/MapView';
import { useMapTours } from '../../map/useMapTours';
import SeoHead from '../../seo/SeoHead';
import { colors, radius, shadow, useLayout } from '../../theme';
import { useToast } from '../../toast';
import { rememberTours } from '../../tourCache';

const NO_TOURS: TourPin[] = [];
const START = { text: '', category: '', chips: [] as string[] };
const PANEL_WIDTH = 360;
const HEADER = 132; // lo que ocupan arriba el buscador y los filtros

/** Filtros que solo salen a la altura de un barrio, cuando ya se compara un tour con otro. */
const quickFilters = (): { id: string; label: string; test: (t: TourPin) => boolean }[] => [
  { id: 'free', label: tr('Gratis'), test: (t) => Number(t.price) === 0 },
  { id: 'short', label: tr('Menos de 2 h'), test: (t) => t.durationMinutes < 120 },
];

/**
 * Explorar: el mapa es la pantalla. De lejos es un globo con los tours agrupados; al acercarse salen la
 * lista de lo que se ve, después las categorías y, en un barrio, los filtros rápidos.
 *
 * El mapa manda: avisa de qué zona se ve y a qué nivel de zoom ("view": 0 mundo, 1 país, 2 ciudad,
 * 3 barrio), y con eso se piden los tours.
 */
export default function Explore() {
  const { wide } = useLayout();
  const insets = useSafeAreaInsets();
  const toast = useToast();
  const focused = useIsFocused();
  const { guia } = useLocalSearchParams();

  const [search, setSearch] = useState(START);
  const [camera, setCamera] = useState<MapCamera>({ world: true });
  const [view, setView] = useState<MapMovedEvent>({
    type: 'moved',
    level: 0,
    box: WORLD,
    place: null,
    front: null,
  });
  const [quick, setQuick] = useState<string[]>([]);
  const [finding, setFinding] = useState(false); // buscando un lugar por su nombre
  const [history, setHistory] = useState<Tour[]>([]);
  const [historyOpen, setHistoryOpen] = useState(false);
  const [selectedId, setSelectedId] = useState<string | null>(null); // pin elegido
  const [hoveredId, setHoveredId] = useState<string | null>(null); // tarjeta que tiene el ratón encima
  const [sheetHeight, setSheetHeight] = useState(210);
  const [sheetMode, setSheetMode] = useState<SheetMode>(SHEET_MODES.PEEK);
  const [peekHeight, setPeekHeight] = useState(PEEK_HEIGHT);
  const [containerHeight, setContainerHeight] = useState(0);

  const [listOpen, setListOpen] = useState(false); // permite abrir la lista accesible desde el globo

  // Al pulsar el nombre de un guía en una ficha se llega aquí con ?guia=usuario.
  const guideRef = useRef<string | null>(null);
  useEffect(() => {
    const rawGuia = Array.isArray(guia) ? guia[0] : guia;
    if (rawGuia && rawGuia !== guideRef.current) {
      guideRef.current = rawGuia;
      setSearch({ ...START, text: `@${rawGuia}` });
      setCamera({ world: true });
    }
  }, [guia]);

  const { tours, total, loading, failed, retry } = useMapTours({
    text: search.text,
    category: search.category,
    box: view.box,
  });

  // "shown" son todos los tours descargados que pasan los filtros rápidos (en nivel 3, barrio).
  // "visible" recorta además a los que caen dentro del recuadro que el usuario ve ahora mismo.
  const shown = useMemo(() => {
    const active = view.level === 3 ? quickFilters().filter((f) => quick.includes(f.id)) : [];
    return (tours ?? NO_TOURS).filter((tour) => active.every((f) => f.test(tour)));
  }, [tours, quick, view.level]);
  const visible = useMemo(() => shown.filter((tour) => inBox(tour, view.box)), [shown, view.box]);

  // El historial cambia cada vez que vuelves de una ficha.
  useFocusEffect(
    useCallback(() => {
      getTourHistory().then(
        (seen) => {
          rememberTours(seen);
          setHistory(seen);
        },
        () => {}, // es un extra: si falla, simplemente no se enseña
      );
    }, []),
  );

  const browsing = view.level > 0 || !!search.text || historyOpen || listOpen;
  const { top } = insets;
  const inset = useMemo(() => {
    if (wide) return { top: HEADER, right: 0, bottom: 0, left: PANEL_WIDTH + 40 };
    const bottom = !browsing
      ? sheetHeight
      : sheetMode === SHEET_MODES.COLLAPSED
        ? COLLAPSED_HEIGHT
        : peekHeight;
    return { top: top + HEADER - 8, right: 0, bottom, left: 0 };
  }, [wide, top, browsing, sheetHeight, sheetMode, peekHeight]);

  function moved(next: MapMovedEvent) {
    setView(next);
    if (next.level > 0) setHistoryOpen(false);
  }

  function searchTours(text: string) {
    setHistoryOpen(false);
    setSearch({ ...START, text });
  }

  // Si el texto es un lugar conocido (ej. "Madrid"), movemos la cámara allí. Si no lo es, caemos a
  // buscar tours por ese texto (ej. "tapas") para que el usuario siempre obtenga algo útil.
  async function goToPlace(name: string) {
    setFinding(true);
    try {
      const place = await findPlace(name);
      if (place) {
        setSearch(START);
        setCamera({ points: placeCorners(place), maxZoom: 13 });
      } else {
        toast(tr('No encontramos el lugar «{name}». Mostrando tours con ese texto.', { name }));
        searchTours(name); // no es un lugar conocido: quizá era el nombre de un tour
      }
    } catch (err) {
      toast(err);
    } finally {
      setFinding(false);
    }
  }

  const backToWorld = useCallback(() => {
    setHistoryOpen(false);
    setListOpen(false);
    setSelectedId(null);
    setSheetMode(SHEET_MODES.PEEK);
    setQuick([]);
    setSearch(START);
    setCamera({ world: true });
  }, []);

  useEffect(() => onExploreReset(backToWorld), [backToWorld]);

  // Con una categoría puesta se conservan las que había: si no, desaparecerían todas menos esa.
  const chips = search.category ? search.chips : topCategories(visible);
  const toggleCategory = (name: string) =>
    setSearch({ ...search, chips, category: search.category === name ? '' : name });
  const toggleQuick = (id: string) =>
    setQuick(quick.includes(id) ? quick.filter((q) => q !== id) : [...quick, id]);
  const filtering = !!search.category || (view.level === 3 && quick.length > 0);

  const list: TourPin[] = historyOpen ? history : visible;
  const place = view.level > 1 ? view.place : null;
  const title = historyOpen
    ? tr('Vistos hace poco')
    : place ?? (view.level > 0 ? tr('En esta zona') : tr('En todo el mundo'));
  const subtitle =
    !historyOpen && tours
      ? [
          plural(visible.length, 'tour'),
          search.text && tr('para «{text}»', { text: search.text }),
          total > (tours?.length ?? 0) && tr('Acércate para ver más'),
        ]
          .filter(Boolean)
          .join(' · ')
      : null;

  const header = (
    <View style={wide ? styles.panelHead : styles.sheetHead}>
      <View style={{ flexDirection: 'row', alignItems: 'center', gap: 12 }}>
        <T variant="heading" aria-level={1} numberOfLines={1} accessibilityLiveRegion="polite" style={{ flex: 1 }}>
          {title}
        </T>
        {historyOpen && (
          <IconButton name="x" size={44} label={tr('Cerrar')} onPress={() => setHistoryOpen(false)} />
        )}
      </View>
      {!historyOpen && tours && (
        <T variant="small" color="soft">
          {plural(visible.length, 'tour')}
          {search.text && ` ${tr('para «{text}»', { text: search.text })}`}
          {total > (tours?.length ?? 0) && `. ${tr('Acércate para ver más')}`}
        </T>
      )}
    </View>
  );

  const nothing =
    !historyOpen && failed && !tours ? (
      <LoadError onRetry={retry} />
    ) : !historyOpen && !tours ? (
      <View style={{ gap: 12, padding: 16 }}>
        <Skeleton style={{ height: 112, borderRadius: radius.md }} />
        {wide && <Skeleton style={{ height: 112, borderRadius: radius.md }} />}
      </View>
    ) : list.length === 0 && !loading ? (
      <View style={{ gap: 12, padding: 20, alignItems: 'flex-start' }}>
        <T color="soft">
          {search.text || filtering ? tr('Nada de lo que ves encaja con la búsqueda.') : tr('Aquí todavía no hay tours.')}
        </T>
        {search.text || filtering ? (
          <Button
            small
            kind="quiet"
            title={tr('Quitar la búsqueda')}
            onPress={() => {
              setQuick([]);
              setSearch(START);
            }}
          />
        ) : (
          <Button small kind="quiet" title={tr('Ver el mundo')} onPress={backToWorld} />
        )}
      </View>
    ) : null;

  return (
    <View
      style={{ flex: 1, backgroundColor: colors.sky, overflow: 'hidden' }}
      onLayout={(e) => setContainerHeight(Math.round(e.nativeEvent.layout.height))}
    >
      <SeoHead
        title={tr('Explorar tours en el mapa')}
        description={tr('Descubre y reserva tours locales sobre un globo interactivo que se convierte en mapa de calles.')}
      />
      <MapView
        tours={shown}
        selectedTourId={hoveredId ?? selectedId}
        camera={camera}
        inset={inset}
        onMoved={moved}
        onSelectTour={setSelectedId}
        style={StyleSheet.absoluteFill}
      />

      {focused && !wide && (
        <StatusScrim
          darkHeader={browsing && sheetMode === SHEET_MODES.FULL}
          past={view.level > 0 && sheetMode !== SHEET_MODES.FULL}
        />
      )}

      <View style={[styles.top, { top: wide ? 20 : top + 12 }, wide && browsing && { left: PANEL_WIDTH + 40 }]}>
        <View style={[styles.search, wide && { width: 460, maxWidth: '100%' }]}>
          <MapSearch
            value={search.text}
            placeholder={view.level === 0 ? tr('¿Adónde vas?') : place ? tr('Busca en {place}', { place }) : tr('Busca en esta zona')}
            placesFirst={view.level === 0}
            loading={finding || loading}
            leading={
              wide ? undefined : (
                <Pressable
                  role="button"
                  accessibilityLabel={tr('Globalest, volver a la vista inicial')}
                  hitSlop={10}
                  onPress={backToWorld}
                >
                  <Logo symbolOnly size={30} />
                </Pressable>
              )
            }
            onPlace={goToPlace}
            onTours={searchTours}
          />
        </View>
        <ScrollView
          horizontal
          showsHorizontalScrollIndicator={false}
          style={styles.chips}
          contentContainerStyle={[styles.chipsInner, wide && { justifyContent: 'center' }]}
        >
          {view.level === 0 && (tours?.length ?? 0) > 0 && (
            <Chip icon="list" label={tr('Ver lista')} selected={listOpen} onPress={() => setListOpen(!listOpen)} />
          )}
          {view.level === 0 && history.length > 0 && (
            <Chip icon="clock" label={tr('Vistos hace poco')} selected={historyOpen} onPress={() => setHistoryOpen(!historyOpen)} />
          )}
          {view.level > 1 &&
            chips.map((name) => (
              <Chip key={name} label={categoryName(name)} selected={search.category === name} onPress={() => toggleCategory(name)} />
            ))}
          {view.level === 3 &&
            quickFilters().map(({ id, label }) => (
              <Chip key={id} label={label} selected={quick.includes(id)} onPress={() => toggleQuick(id)} />
            ))}
        </ScrollView>
      </View>

      {!browsing && (
        <Front
          front={view.front}
          loading={!tours && !failed}
          failed={failed && !tours}
          wide={wide}
          onRetry={retry}
          onLayout={!wide ? (e) => setSheetHeight(Math.round(e.nativeEvent.layout.height)) : undefined}
          onGo={(points) => setCamera({ points, maxZoom: 13 })}
        />
      )}

      {browsing && wide && (
        <Animated.View entering={FadeInLeft.duration(260)} style={styles.panel}>
          {header}
          {nothing ?? <Column tours={list} selectedId={selectedId} onHover={setHoveredId} />}
        </Animated.View>
      )}

      {browsing && !wide && (
        <MobileTourSheet
          containerHeight={containerHeight}
          topInset={top}
          mode={sheetMode}
          onModeChange={setSheetMode}
          peekHeight={peekHeight}
          onPeekHeight={setPeekHeight}
          title={title}
          subtitle={subtitle}
          historyOpen={historyOpen}
          onCloseHistory={() => setHistoryOpen(false)}
          tours={list}
          selectedId={selectedId}
          onSelect={setSelectedId}
          emptyContent={nothing}
          carouselContent={<Carousel tours={list} selectedId={selectedId} onSelect={setSelectedId} />}
        />
      )}
    </View>
  );
}

/** La portada del globo: propone el sitio que tienes delante. Al girarlo, cambia. */
function Front({
  front,
  loading,
  failed,
  wide,
  onRetry,
  onGo,
  onLayout,
}: {
  front: MapMovedEvent['front'];
  loading: boolean;
  failed: boolean;
  wide: boolean;
  onRetry: () => void;
  onGo: (points: [number, number][]) => void;
  onLayout?: (event: LayoutChangeEvent) => void;
}) {
  let content = null;
  if (failed) {
    content = (
      <>
        <T variant="strong">{tr('No se han podido cargar los tours')}</T>
        <Button kind="brand" title={tr('Reintentar')} onPress={onRetry} />
      </>
    );
  } else if (front) {
    content = (
      <>
        <View style={{ gap: 2 }}>
          <T variant="heading" aria-level={1} numberOfLines={2} accessibilityLiveRegion="polite">{front.name}</T>
          {front.count > 1 && (
            <T color="soft">
              {front.count === 2 ? tr('y otro tour por la zona') : tr('y otros {n} tours por la zona', { n: front.count - 1 })}
            </T>
          )}
        </View>
        <Button
          kind="brand"
          title={front.count > 1 ? tr('Ver {n} tours', { n: front.count }) : tr('Ver el tour')}
          onPress={() => onGo(front.points)}
        />
      </>
    );
  } else {
    content = <T color="soft">{loading ? tr('Buscando tours…') : tr('Gira el globo: por este lado todavía no hay tours.')}</T>;
  }
  return (
    <Animated.View entering={FadeIn.duration(200)} onLayout={onLayout} style={[wide ? styles.frontWide : styles.sheet, styles.front]}>
      {content}
    </Animated.View>
  );
}

/** En el ordenador, la lista en vertical. El tour elegido en el mapa sube al principio. */
function Column({
  tours,
  selectedId,
  onHover,
}: {
  tours: readonly TourPin[];
  selectedId: string | null;
  onHover: (id: string | null) => void;
}) {
  const list = useRef<ComponentRef<typeof FlatList<TourPin>>>(null);
  const chosen = tours.find((t) => t.id === selectedId);
  const ordered = chosen ? [chosen, ...tours.filter((t) => t !== chosen)] : [...tours];

  useEffect(() => {
    if (selectedId) list.current?.scrollToOffset({ offset: 0, animated: true });
  }, [selectedId]);

  return (
    <FlatList
      ref={list}
      data={ordered}
      keyExtractor={(tour) => tour.id}
      initialNumToRender={6}
      renderItem={({ item }) => <TourCard row tour={item} onHover={onHover} />}
      contentContainerStyle={{ gap: 14, paddingHorizontal: 16, paddingTop: 4, paddingBottom: 20 }}
    />
  );
}

/**
 * En el móvil, tarjetas que se pasan con el dedo. Pasar a una señala su pin, y pulsar un pin trae su
 * tarjeta. El mapa no se mueve: lo que ves y lo que hay en la lista siguen siendo lo mismo.
 */
function Carousel({
  tours,
  selectedId,
  onSelect,
}: {
  tours: readonly TourPin[];
  selectedId: string | null;
  onSelect: (id: string) => void;
}) {
  const { width } = useLayout();
  const scroll = useRef<ComponentRef<typeof FlatList<TourPin>>>(null);
  const shown = useRef<string | null>(null); // el tour que está centrado ahora
  const settle = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);
  const step = Math.min(width - 56, 340) + 12;

  useEffect(() => {
    const index = tours.findIndex((t) => t.id === selectedId);
    if (index >= 0 && shown.current !== selectedId) {
      shown.current = selectedId;
      scroll.current?.scrollToOffset({ offset: index * step, animated: true });
    }
  }, [selectedId, tours, step]);

  useEffect(() => () => clearTimeout(settle.current), []);

  function onScroll(event: NativeSyntheticEvent<NativeScrollEvent>) {
    const { x } = event.nativeEvent.contentOffset;
    clearTimeout(settle.current);
    // La web no avisa de que el carrusel se ha parado, así que se espera a que deje de moverse.
    settle.current = setTimeout(() => {
      const tour = tours[Math.round(x / step)];
      if (!tour || shown.current === tour.id) return;
      shown.current = tour.id;
      onSelect(tour.id);
    }, 140);
  }

  return (
    <FlatList
      ref={scroll}
      horizontal
      data={tours}
      keyExtractor={(tour) => tour.id}
      getItemLayout={(_, index) => ({ length: step, offset: 16 + step * index, index })}
      initialNumToRender={3}
      showsHorizontalScrollIndicator={false}
      snapToInterval={step}
      decelerationRate="fast"
      onScroll={onScroll}
      scrollEventThrottle={32}
      renderItem={({ item }) => (
        <View style={{ width: step, paddingRight: 12 }}>
          <TourCard row tour={item} />
        </View>
      )}
      contentContainerStyle={{ paddingHorizontal: 16, paddingTop: 4, paddingBottom: 16 }}
    />
  );
}

/** Las ocho categorías más repetidas en los tours que se ven. */
function topCategories(tours: readonly TourPin[]): string[] {
  const counts = new Map<string, number>();
  for (const tour of tours) {
    for (const name of tour.categories ?? []) counts.set(name, (counts.get(name) ?? 0) + 1);
  }
  return [...counts]
    .sort((a, b) => b[1] - a[1])
    .slice(0, 8)
    .map(([name]) => name);
}

const styles = StyleSheet.create({
  // "box-none": entre el buscador y los filtros, el dedo llega al mapa.
  top: { position: 'absolute', left: 0, right: 0, gap: 12, zIndex: 2, pointerEvents: 'box-none' },
  search: { alignSelf: 'center', width: '100%', paddingHorizontal: 16, zIndex: 2 },
  chips: { flexGrow: 0, pointerEvents: 'box-none' },
  chipsInner: { flexGrow: 1, gap: 8, paddingHorizontal: 16, pointerEvents: 'box-none' },
  panel: {
    position: 'absolute',
    left: 20,
    top: 20,
    bottom: 20,
    width: PANEL_WIDTH,
    borderRadius: 24,
    backgroundColor: colors.surface,
    overflow: 'hidden',
    ...shadow,
  },
  panelHead: { gap: 2, paddingHorizontal: 20, paddingTop: 18, paddingBottom: 14 },
  sheet: {
    position: 'absolute',
    left: 0,
    right: 0,
    bottom: 0,
    borderTopLeftRadius: 24,
    borderTopRightRadius: 24,
    backgroundColor: colors.surface,
    ...shadow,
  },
  sheetHead: { paddingHorizontal: 20, paddingTop: 14, paddingBottom: 10 },
  front: { gap: 16, padding: 20 },
  frontWide: {
    position: 'absolute',
    left: 20,
    bottom: 20,
    width: PANEL_WIDTH,
    borderRadius: 24,
    backgroundColor: colors.surface,
    ...shadow,
  },
});
