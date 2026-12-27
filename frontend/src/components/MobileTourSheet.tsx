import Feather from '@expo/vector-icons/Feather';
import { Image } from 'expo-image';
import { useEffect, useRef, useState, type ComponentRef, type ReactNode, type RefObject } from 'react';
import {
  FlatList,
  PanResponder,
  Pressable,
  ScrollView,
  StyleSheet,
  View,
  type GestureResponderHandlers,
  type LayoutChangeEvent,
  type NativeScrollEvent,
  type NativeSyntheticEvent,
  type ViewStyle,
} from 'react-native';
import Animated, {
  Extrapolation,
  interpolate,
  useAnimatedReaction,
  useAnimatedStyle,
  useReducedMotion,
  useSharedValue,
  withSpring,
  withTiming,
} from 'react-native-reanimated';
import Svg, { Defs, LinearGradient, Rect, Stop } from 'react-native-svg';
import { scheduleOnRN } from 'react-native-worklets';
import { getTourQuietly, imageUrl, type TourPin } from '../api';
import { categoryName, formatPrice } from '../format';
import { tr } from '../i18n';
import { colors, fonts, isWeb, radius, shadow, useLayout } from '../theme';
import { recallFullTour, rememberTours } from '../tourCache';
import {
  clampSheetHeight,
  COLLAPSED_HEIGHT,
  FADE,
  headerSwipeGoesNext,
  PEEK_HEIGHT,
  resolveNextSheetMode,
  SHEET_MODES,
  sheetStage,
  targetHeightForMode,
  type SheetMode,
} from './sheetSnap';
import { openTour, TourCover, tourFacts } from './TourCard';
import { Button, IconButton, T, Touch } from './ui';

export { clampSheetHeight, COLLAPSED_HEIGHT, PEEK_HEIGHT, resolveNextSheetMode, SHEET_MODES };

type SheetTour = TourPin & {
  description?: string;
  authorUsername?: string | null;
  stops?: readonly { latitude: number | string; longitude: number | string }[];
};

const SPRING_CONFIG = { damping: 24, stiffness: 240, mass: 0.9 };

/**
 * Panel inferior móvil con tres estados:
 * - collapsed: barra compacta para ver casi todo el mapa.
 * - peek: cabecera + carrusel horizontal de tours.
 * - full: pantalla completa con feed vertical paginado estilo TikTok.
 *
 * El panel mide siempre lo mismo, la pantalla entera, y lo que cambia es cuánto asoma por abajo. Así,
 * al arrastrarlo, la foto solo se destapa: si cambiara de alto, se recortaría otra vez en cada fotograma.
 */
export default function MobileTourSheet({
  containerHeight,
  topInset = 0,
  mode,
  onModeChange,
  peekHeight: wantedPeek = PEEK_HEIGHT,
  onPeekHeight,
  title,
  subtitle,
  historyOpen,
  onCloseHistory,
  tours,
  selectedId,
  onSelect,
  emptyContent,
  carouselContent,
}: {
  containerHeight: number;
  topInset?: number;
  mode: SheetMode;
  onModeChange: (mode: SheetMode) => void;
  peekHeight?: number;
  onPeekHeight?: (height: number) => void;
  title: string;
  subtitle?: string | null;
  historyOpen?: boolean;
  onCloseHistory?: () => void;
  tours: readonly SheetTour[];
  selectedId?: string | null;
  onSelect: (id: string) => void;
  emptyContent?: ReactNode;
  carouselContent?: ReactNode;
}) {
  const reducedMotion = useReducedMotion();
  // Nunca más alto que la pantalla: con el móvil en horizontal, los botones quedaban fuera.
  const maxHeight = containerHeight || 640;
  const peekHeight = Math.min(wantedPeek, maxHeight - 40);
  const isFull = mode === SHEET_MODES.FULL;

  const heightValue = useSharedValue(targetHeightForMode(mode, maxHeight, peekHeight));
  const dragStartHeight = useRef(targetHeightForMode(mode, maxHeight, peekHeight));
  const latestRef = useRef({ mode, maxHeight, peekHeight, onModeChange, reducedMotion });
  const measured = useRef({ header: 0, content: 0 });
  const [headerHeight, setHeaderHeight] = useState(0);
  const nextTour = useRef(() => {}); // lo rellena el feed
  const releaseVelocity = useRef(0); // el muelle sigue a la velocidad que llevaba el dedo
  const [panHandlers, setPanHandlers] = useState<GestureResponderHandlers>({});

  // "mode" es adónde va el panel; "stage", por dónde va. Solo cambia al cruzar una frontera, no en cada fotograma.
  const [stage, setStage] = useState(() =>
    sheetStage(targetHeightForMode(mode, maxHeight, peekHeight), peekHeight, maxHeight),
  );
  useAnimatedReaction(
    () => sheetStage(heightValue.value, peekHeight, maxHeight),
    (now, before) => {
      if (now !== before) scheduleOnRN(setStage, now);
    },
    [peekHeight, maxHeight],
  );
  const isCollapsed = stage === 'collapsed';
  const isDark = stage === 'high' || stage === 'full';
  const showFeed = !emptyContent && (stage === 'low' || isDark);
  const showList = !emptyContent && (stage === 'peek' || stage === 'low' || stage === 'high');

  useEffect(() => {
    latestRef.current = { mode, maxHeight, peekHeight, onModeChange, reducedMotion };
  }, [mode, maxHeight, peekHeight, onModeChange, reducedMotion]);

  useEffect(() => {
    const target = targetHeightForMode(mode, maxHeight, peekHeight);
    heightValue.set(snapTo(target, reducedMotion, releaseVelocity.current));
    releaseVelocity.current = 0;
  }, [mode, maxHeight, peekHeight, reducedMotion, heightValue]);

  useEffect(() => {
    const responder = PanResponder.create({
      onStartShouldSetPanResponder: () => false,
      onMoveShouldSetPanResponder: (_, g) => Math.abs(g.dy) > 6 && Math.abs(g.dy) > Math.abs(g.dx),
      onPanResponderGrant: () => {
        // Desde donde está, no desde donde iba: se puede coger a medio camino sin que dé un salto.
        dragStartHeight.current = heightValue.get();
      },
      onPanResponderMove: (_, g) => {
        const { maxHeight: currentMax } = latestRef.current;
        heightValue.set(clampSheetHeight(dragStartHeight.current - g.dy, COLLAPSED_HEIGHT, currentMax));
      },
      onPanResponderRelease: (_, g) => {
        if (headerSwipeGoesNext(dragStartHeight.current, latestRef.current.maxHeight, g.dy)) nextTour.current();
        const {
          mode: currentMode,
          maxHeight: currentMax,
          peekHeight: peek,
          onModeChange: notify,
          reducedMotion: reduce,
        } = latestRef.current;
        const nextHeight = clampSheetHeight(dragStartHeight.current - g.dy, COLLAPSED_HEIGHT, currentMax);
        const nextMode = resolveNextSheetMode({
          currentMode,
          currentHeight: nextHeight,
          vy: g.vy,
          minHeight: COLLAPSED_HEIGHT,
          peekHeight: peek,
          maxHeight: currentMax,
        });
        if (nextMode === currentMode) {
          heightValue.set(snapTo(targetHeightForMode(currentMode, currentMax, peek), reduce, -g.vy * 1000));
        } else {
          releaseVelocity.current = -g.vy * 1000;
          notify(nextMode);
        }
      },
      onPanResponderTerminate: () => {
        const { mode: currentMode, maxHeight: currentMax, peekHeight: peek, reducedMotion: reduce } = latestRef.current;
        heightValue.set(snapTo(targetHeightForMode(currentMode, currentMax, peek), reduce));
      },
    });
    setPanHandlers(responder.panHandlers);
  }, [heightValue]);

  const slide = useAnimatedStyle(() => {
    const top = Math.max(0, maxHeight - heightValue.value); // el mapa que queda a la vista
    return {
      transform: [{ translateY: top }],
      borderTopLeftRadius: Math.min(24, top),
      borderTopRightRadius: Math.min(24, top),
    };
  });
  // Al llegar arriba, el contenido se para debajo de la hora y la batería mientras el fondo sigue subiendo.
  const keepBelowStatusBar = useAnimatedStyle(() => ({
    transform: [{ translateY: Math.max(0, topInset - Math.max(0, maxHeight - heightValue.value)) }],
  }));
  const fadeIn = useAnimatedStyle(() => ({
    opacity: interpolate(
      (heightValue.value - peekHeight) / (maxHeight - peekHeight),
      [FADE.from, FADE.to],
      [0, 1],
      Extrapolation.CLAMP,
    ),
  }));

  // En "peek" el panel mide lo que su contenido (letra grande, avisos...), sin hueco debajo.
  // El mínimo evita que se encoja mientras la lista está vacía.
  function measure(part: 'header' | 'content', event: LayoutChangeEvent) {
    if (isCollapsed || (emptyContent && isDark)) return;
    measured.current[part] = event.nativeEvent.layout.height;
    const { header, content } = measured.current;
    if (header && content) onPeekHeight?.(Math.max(PEEK_HEIGHT, Math.ceil(header + content)));
  }

  function cycleHandle() {
    if (mode !== SHEET_MODES.PEEK) onModeChange(SHEET_MODES.PEEK);
    else onModeChange(SHEET_MODES.FULL);
  }

  const iconColor = isDark ? colors.white : colors.ink;
  const iconBack = isDark ? 'rgba(255,255,255,0.16)' : colors.mist;

  return (
    <Animated.View style={[styles.sheet, { height: maxHeight, zIndex: isFull ? 10 : 4 }, slide]}>
      <Animated.View style={[StyleSheet.absoluteFill, styles.night, fadeIn]} />
      <Animated.View style={[{ height: maxHeight - topInset }, keepBelowStatusBar]}>
        <View
          {...panHandlers}
          onLayout={(e) => {
            setHeaderHeight(Math.round(e.nativeEvent.layout.height));
            measure('header', e);
          }}
          style={[styles.dragArea, isWeb && styles.webDrag]}
        >
          <Pressable
            role="button"
            accessibilityLabel={
              isCollapsed ? tr('Mostrar tours') : isFull ? tr('Volver al mapa') : tr('Ver tours a pantalla completa')
            }
            onPress={cycleHandle}
            style={styles.handleTouch}
          >
            <View style={[styles.handleBar, isDark && styles.handleBarFull]} />
          </Pressable>

          <View style={[styles.headerRow, isCollapsed && styles.headerRowCollapsed]}>
            <View style={styles.titleBlock}>
              <T
                variant={isCollapsed ? 'strong' : 'heading'}
                aria-level={1}
                numberOfLines={1}
                accessibilityLiveRegion="polite"
                style={isDark ? styles.textWhite : undefined}
              >
                {title}
              </T>
              {!!subtitle && (
                <T variant="small" color="soft" numberOfLines={1} style={isDark ? styles.textWhiteSoft : undefined}>
                  {subtitle}
                </T>
              )}
            </View>

            <View style={styles.actions}>
              {!isCollapsed && (
                <IconButton
                  name="chevron-down"
                  size={44}
                  color={iconColor}
                  back={iconBack}
                  label={isFull ? tr('Volver al mapa') : tr('Esconder panel')}
                  onPress={() => onModeChange(isFull ? SHEET_MODES.PEEK : SHEET_MODES.COLLAPSED)}
                />
              )}
              {!isFull && (
                <IconButton
                  name="chevron-up"
                  size={44}
                  color={iconColor}
                  back={iconBack}
                  label={isCollapsed ? tr('Subir panel') : tr('Ver a pantalla completa')}
                  onPress={() => onModeChange(isCollapsed ? SHEET_MODES.PEEK : SHEET_MODES.FULL)}
                />
              )}
              {historyOpen && (
                <IconButton name="x" size={44} color={iconColor} back={iconBack} label={tr('Cerrar')} onPress={onCloseHistory} />
              )}
            </View>
          </View>
        </View>

        {!isCollapsed && (
          <View style={styles.body}>
            {!!emptyContent && (
              <View onLayout={(e) => measure('content', e)} style={[styles.empty, isDark && styles.emptyFull]}>
                {emptyContent}
              </View>
            )}
            {showList && <View onLayout={(e) => measure('content', e)}>{carouselContent}</View>}
            {showFeed && (
              // Encima de las tarjetas, que se quedan debajo hasta que la foto las tapa del todo.
              // Sube por detrás de la cabecera: la foto llega hasta el borde de arriba.
              <Animated.View style={[StyleSheet.absoluteFill, { top: -(headerHeight + topInset) }, fadeIn]}>
                <TikTokTourFeed
                  nextRef={nextTour}
                  headerSpace={headerHeight + topInset}
                  tours={tours}
                  selectedId={selectedId}
                  onSelect={onSelect}
                  onShowOnMap={(tourId) => {
                    onSelect(tourId);
                    onModeChange(SHEET_MODES.PEEK);
                  }}
                />
              </Animated.View>
            )}
          </View>
        )}
      </Animated.View>
    </Animated.View>
  );
}

function snapTo(target: number, reducedMotion: boolean, velocity = 0) {
  return reducedMotion ? withTiming(target, { duration: 1 }) : withSpring(target, { ...SPRING_CONFIG, velocity });
}

/**
 * Feed vertical paginado a pantalla completa: cada tour ocupa todo el alto disponible
 * y se puede pasar con el dedo hacia arriba o abajo como en TikTok.
 */
function TikTokTourFeed({
  nextRef,
  headerSpace,
  tours,
  selectedId,
  onSelect,
  onShowOnMap,
}: {
  nextRef: RefObject<() => void>;
  headerSpace: number;
  tours: readonly SheetTour[];
  selectedId?: string | null;
  onSelect: (id: string) => void;
  onShowOnMap: (tourId: string) => void;
}) {
  const [feedHeight, setFeedHeight] = useState(0);
  // Se abre por el tour elegido. Lo coloca la propia lista: moverla a mano fallaba si aún no lo había dibujado.
  const [firstIndex] = useState(() => Math.max(0, tours.findIndex((t) => t.id === selectedId)));
  const reducedMotion = useReducedMotion();
  const list = useRef<ComponentRef<typeof FlatList<SheetTour>>>(null);
  const indexRef = useRef(firstIndex);
  const shownRef = useRef(tours[firstIndex]?.id);
  const settleRef = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);

  useEffect(() => () => clearTimeout(settleRef.current), []);

  useEffect(() => {
    nextRef.current = () => {
      const next = Math.min(tours.length - 1, indexRef.current + 1);
      list.current?.scrollToOffset({ offset: next * feedHeight, animated: !reducedMotion });
    };
    return () => {
      nextRef.current = () => {};
    };
  }, [nextRef, tours.length, feedHeight, reducedMotion]);

  function onScroll(event: NativeSyntheticEvent<NativeScrollEvent>) {
    if (feedHeight <= 0) return;
    const { y } = event.nativeEvent.contentOffset;
    const index = Math.max(0, Math.min(tours.length - 1, Math.round(y / feedHeight)));
    indexRef.current = index;
    clearTimeout(settleRef.current);
    // La web no emite momentumScrollEnd con fiabilidad; esperamos a que el scroll se detenga.
    settleRef.current = setTimeout(() => {
      const tour = tours[index];
      if (!tour || shownRef.current === tour.id) return;
      shownRef.current = tour.id;
      onSelect(tour.id);
    }, 120);
  }

  return (
    <View
      style={styles.feedContainer}
      onLayout={(e) => {
        const nextHeight = Math.round(e.nativeEvent.layout.height);
        if (nextHeight > 0 && nextHeight !== feedHeight) setFeedHeight(nextHeight);
      }}
    >
      {feedHeight > 0 && (
        <FlatList
          ref={list}
          data={tours}
          initialScrollIndex={firstIndex}
          keyExtractor={(tour) => tour.id}
          pagingEnabled
          snapToInterval={feedHeight}
          snapToAlignment="start"
          decelerationRate="fast"
          showsVerticalScrollIndicator={false}
          getItemLayout={(_, index) => ({ length: feedHeight, offset: feedHeight * index, index })}
          initialNumToRender={2}
          maxToRenderPerBatch={2}
          windowSize={3}
          onScroll={onScroll}
          scrollEventThrottle={32}
          renderItem={({ item, index }) => (
            <TourReelItem
              tour={item}
              index={index}
              total={tours.length}
              height={feedHeight}
              headerSpace={headerSpace}
              onShowOnMap={() => onShowOnMap(item.id)}
            />
          )}
        />
      )}
    </View>
  );
}

/**
 * Las fotos del tour que van después de la portada. El mapa solo trae la portada, así que las demás se
 * piden al acercarse a la tarjeta, sin apuntar el tour en el historial. Si falla, se queda la portada.
 */
function useMorePhotos(tour: SheetTour): string[] {
  const [urls, setUrls] = useState<string[] | undefined>(() => {
    const full = recallFullTour(tour.id);
    return Array.isArray(full?.imageUrls) ? (full.imageUrls as string[]) : tour.imageUrls;
  });

  useEffect(() => {
    if (recallFullTour(tour.id)) return undefined;
    let current = true;
    getTourQuietly(tour.id).then(
      (full) => {
        rememberTours([full]);
        if (current) setUrls(full.imageUrls);
      },
      () => {},
    );
    return () => {
      current = false;
    };
  }, [tour.id]);

  return (urls ?? [])
    .slice(1)
    .map((url) => imageUrl(url, 'media'))
    .filter((u): u is string => Boolean(u));
}

/** Oscurece la foto detrás de un texto. "stops": la opacidad arriba, a un 30 % y abajo. */
function Shade({ id, stops }: { id: string; stops: [number, number, number] }) {
  return (
    <Svg
      width="100%"
      height="100%"
      style={StyleSheet.absoluteFill}
      viewBox="0 0 100 100"
      preserveAspectRatio="none"
      pointerEvents="none"
      aria-hidden
    >
      <Defs>
        <LinearGradient id={id} x1="0" y1="0" x2="0" y2="1">
          {stops.map((opacity, i) => (
            <Stop key={i} offset={[0, 0.3, 1][i]} stopColor="#000000" stopOpacity={opacity} />
          ))}
        </LinearGradient>
      </Defs>
      <Rect x="0" y="0" width="100" height="100" fill={`url(#${id})`} />
    </Svg>
  );
}

function TourReelItem({
  tour,
  index,
  total,
  height,
  headerSpace,
  onShowOnMap,
}: {
  tour: SheetTour;
  index: number;
  total: number;
  height: number;
  headerSpace: number; // lo que tapa la cabecera del panel
  onShowOnMap: () => void;
}) {
  const { width } = useLayout();
  const room = height - headerSpace;
  const short = room < 300; // móvil en horizontal: solo lo imprescindible
  const tight = room < 460; // móvil pequeño
  const more = useMorePhotos(tour);
  const [photo, setPhoto] = useState(0); // la foto que se ve
  const firstCategory = tour.categories?.[0];
  const meta = [tourFacts(tour), tour.authorUsername && `@${tour.authorUsername}`].filter(Boolean).join(' · ');

  return (
    <View style={[styles.reelItem, isWeb && styles.webSnap, { height }]}>
      {/* Sin scrollEnabled={false} aunque haya una sola foto: en la web pone touch-action: none y bloquea
          también el gesto vertical, el de pasar de tour. */}
      <ScrollView
        horizontal
        pagingEnabled
        bounces={false}
        showsHorizontalScrollIndicator={false}
        scrollEventThrottle={32}
        onScroll={(e) => setPhoto(Math.max(0, Math.min(more.length, Math.round(e.nativeEvent.contentOffset.x / width))))}
        style={StyleSheet.absoluteFill}
      >
        <TourCover tour={tour} photoSize="media" preview style={{ width, height }} />
        {more.map((url, i) => (
          <Image
            key={url}
            source={i <= photo ? url : null} // solo se descarga la siguiente
            style={{ width, height }}
            contentFit="cover"
            transition={250}
            alt={tr('Foto {n} de {name}', { n: i + 2, name: tour.name })}
          />
        ))}
      </ScrollView>

      <View style={[styles.shadeTop, { height: headerSpace + 56 }]} pointerEvents="none">
        <Shade id={`reel-top-${tour.id}`} stops={[0.72, 0.56, 0]} />
      </View>

      {/* Los textos dejan pasar el dedo: así se puede deslizar la foto también desde encima de ellos. */}
      {!short && (
        <View style={[styles.reelTop, { top: headerSpace + 6 }]} pointerEvents="none">
          <View style={styles.reelTopLeft}>
            {tour.promoted ? (
              <View style={styles.badge}>
                <T variant="small" style={styles.badgeText}>{tr('Promocionado')}</T>
              </View>
            ) : firstCategory ? (
              <View style={styles.badgeDark}>
                <T variant="small" style={styles.badgeDarkText}>{categoryName(firstCategory)}</T>
              </View>
            ) : null}
          </View>
          <View style={styles.counterPill}>
            <T variant="small" style={styles.counterText}>{`${index + 1} / ${total}`}</T>
          </View>
        </View>
      )}

      <View style={[styles.reelBottom, short && styles.reelBottomShort]} pointerEvents="box-none">
        {/* El oscurecido mide lo que el texto: así se lee igual en una pantalla baja que en una alta. */}
        <Shade id={`reel-bottom-${tour.id}`} stops={[0, 0.66, 0.9]} />
        <View style={styles.reelInfo} pointerEvents="none">
          {more.length > 0 && (
            <View role="img" accessibilityLabel={tr('Foto {n} de {name}', { n: photo + 1, name: more.length + 1 })} style={styles.dots}>
              {[tour.id, ...more].map((key, i) => (
                <View key={key} style={[styles.dot, i === photo && styles.dotOn]} />
              ))}
            </View>
          )}
          <T variant="title" numberOfLines={short ? 1 : 3} style={[styles.reelTitle, tight && styles.reelTitleTight]}>{tour.name}</T>
          {!!meta && <T variant="small" numberOfLines={1} style={styles.reelMeta}>{meta}</T>}
          {!!tour.description && (
            <T variant="body" numberOfLines={short ? 1 : tight ? 2 : 3} style={styles.reelDesc}>{tour.description}</T>
          )}
        </View>

        <View style={styles.reelFooter} pointerEvents="box-none">
          <View style={styles.reelPriceBlock} pointerEvents="none">
            <T variant="small" style={styles.reelPriceLabel}>
              {Number(tour.price) > 0 ? tr('Desde') : tr('Acceso')}
            </T>
            <T variant="heading" style={styles.reelPriceValue}>{formatPrice(tour.price)}</T>
          </View>

          <View style={styles.reelButtons}>
            <Touch
              onPress={onShowOnMap}
              accessibilityLabel={tr('Ver en mapa')}
              style={styles.mapPill}
            >
              <Feather name="map-pin" size={18} color={colors.white} aria-hidden />
              <T variant="small" style={styles.mapPillText}>{tr('Mapa')}</T>
            </Touch>
            <Button
              small
              kind="brand"
              title={tr('Ver tour')}
              onPress={() => openTour(tour.id)}
            />
          </View>
        </View>

        {index === 0 && total > 1 && !tight && (
          <View style={styles.swipeHint} pointerEvents="none">
            <Feather name="chevrons-up" size={16} color="rgba(255,255,255,0.78)" aria-hidden />
            <T variant="small" style={styles.swipeHintText}>{tr('Desliza para ver el siguiente tour')}</T>
          </View>
        )}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  sheet: {
    position: 'absolute',
    left: 0,
    right: 0,
    top: 0,
    overflow: 'hidden',
    backgroundColor: colors.surface,
    ...shadow,
  },
  night: { backgroundColor: colors.night },
  dragArea: {
    zIndex: 1, // la foto pasa por detrás
    paddingHorizontal: 16,
    paddingBottom: 6,
  },
  webDrag: {
    userSelect: 'none',
    touchAction: 'none',
  } as ViewStyle,
  handleTouch: {
    alignItems: 'center',
    justifyContent: 'center',
    minHeight: 20,
    paddingTop: 6,
    paddingBottom: 2,
  },
  handleBar: {
    width: 40,
    height: 4,
    borderRadius: radius.full,
    backgroundColor: colors.control,
  },
  handleBarFull: {
    backgroundColor: 'rgba(255,255,255,0.48)',
  },
  headerRow: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    minHeight: 44,
  },
  headerRowCollapsed: {
    minHeight: 44,
  },
  titleBlock: {
    flex: 1,
    minWidth: 0,
    flexDirection: 'column',
  },
  actions: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 4,
  },
  textWhite: { color: colors.white },
  textWhiteSoft: { color: 'rgba(255,255,255,0.78)' },
  body: {
    flex: 1,
    minHeight: 0,
  },
  empty: { backgroundColor: colors.surface },
  emptyFull: {
    flex: 1,
    justifyContent: 'center',
    borderTopLeftRadius: 20,
    borderTopRightRadius: 20,
  },
  feedContainer: {
    flex: 1,
    backgroundColor: colors.night,
  },
  reelItem: {
    width: '100%',
    overflow: 'hidden',
    backgroundColor: colors.night,
  },
  // En la web, un gesto rápido se saltaba varios tours: así se para en cada uno.
  webSnap: { scrollSnapAlign: 'start', scrollSnapStop: 'always' } as ViewStyle,
  shadeTop: {
    position: 'absolute',
    left: 0,
    right: 0,
    top: 0,
  },
  reelTop: {
    position: 'absolute',
    left: 0,
    right: 0,
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: 16,
  },
  reelTopLeft: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  badge: {
    paddingHorizontal: 12,
    paddingVertical: 5,
    borderRadius: radius.full,
    backgroundColor: colors.white,
  },
  badgeText: {
    fontFamily: fonts.display,
    fontSize: 13,
    lineHeight: 17,
    color: '#111111',
  },
  badgeDark: {
    paddingHorizontal: 12,
    paddingVertical: 5,
    borderRadius: radius.full,
    backgroundColor: 'rgba(0,0,0,0.48)',
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.22)',
  },
  badgeDarkText: {
    fontFamily: fonts.bold,
    fontSize: 13,
    lineHeight: 17,
    color: colors.white,
  },
  counterPill: {
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: radius.full,
    backgroundColor: 'rgba(0,0,0,0.48)',
  },
  counterText: {
    fontFamily: fonts.bold,
    fontSize: 12,
    lineHeight: 16,
    color: colors.white,
  },
  reelBottom: {
    position: 'absolute',
    left: 0,
    right: 0,
    bottom: 0,
    paddingHorizontal: 16,
    paddingTop: 72,
    paddingBottom: 16,
    gap: 14,
  },
  reelBottomShort: {
    paddingTop: 40,
    paddingBottom: 12,
    gap: 8,
  },
  reelInfo: {
    maxWidth: 560,
    gap: 6,
  },
  dots: {
    flexDirection: 'row',
    gap: 6,
    marginBottom: 6,
  },
  dot: {
    width: 6,
    height: 6,
    borderRadius: 3,
    backgroundColor: 'rgba(255,255,255,0.45)',
  },
  dotOn: {
    width: 18,
    backgroundColor: colors.white,
  },
  reelTitle: {
    fontSize: 26,
    lineHeight: 32,
    color: colors.white,
  },
  reelTitleTight: {
    fontSize: 22,
    lineHeight: 27,
  },
  reelMeta: {
    fontFamily: fonts.medium,
    color: 'rgba(255,255,255,0.88)',
  },
  reelDesc: {
    fontSize: 15,
    lineHeight: 22,
    color: 'rgba(255,255,255,0.84)',
  },
  reelFooter: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    gap: 12,
  },
  reelPriceBlock: {
    minWidth: 0,
  },
  reelPriceLabel: {
    fontSize: 12,
    lineHeight: 16,
    color: 'rgba(255,255,255,0.78)',
  },
  reelPriceValue: {
    fontSize: 22,
    lineHeight: 26,
    color: colors.white,
  },
  reelButtons: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  mapPill: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 6,
    minHeight: 44,
    paddingHorizontal: 14,
    borderRadius: 10,
    backgroundColor: 'rgba(255,255,255,0.18)',
    borderWidth: 1,
    borderColor: 'rgba(255,255,255,0.34)',
  },
  mapPillText: {
    fontFamily: fonts.bold,
    color: colors.white,
  },
  swipeHint: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 6,
    paddingTop: 2,
  },
  swipeHintText: {
    fontSize: 12,
    lineHeight: 16,
    color: 'rgba(255,255,255,0.78)',
  },
});
