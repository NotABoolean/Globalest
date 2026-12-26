import Feather from '@expo/vector-icons/Feather';
import { Image } from 'expo-image';
import { useEffect, useRef, useState } from 'react';
import { FlatList, PanResponder, Pressable, ScrollView, StyleSheet, View } from 'react-native';
import Animated, { useAnimatedStyle, useReducedMotion, useSharedValue, withSpring, withTiming } from 'react-native-reanimated';
import Svg, { Defs, LinearGradient, Rect, Stop } from 'react-native-svg';
import { getTourQuietly, imageUrl } from '../api';
import { categoryName, formatPrice } from '../format';
import { tr } from '../i18n';
import { colors, fonts, isWeb, radius, shadow, useLayout } from '../theme';
import { recallFullTour, rememberTours } from '../tourCache';
import {
  clampSheetHeight,
  COLLAPSED_HEIGHT,
  PEEK_HEIGHT,
  resolveNextSheetMode,
  SHEET_MODES,
  targetHeightForMode,
} from './sheetSnap';
import { openTour, TourCover, tourFacts } from './TourCard';
import { Button, IconButton, T, Touch } from './ui';

export { clampSheetHeight, COLLAPSED_HEIGHT, PEEK_HEIGHT, resolveNextSheetMode, SHEET_MODES };

const SPRING_CONFIG = { damping: 24, stiffness: 240, mass: 0.9 };

/**
 * Panel inferior móvil con tres estados:
 * - collapsed: barra compacta para ver casi todo el mapa.
 * - peek: cabecera + carrusel horizontal de tours.
 * - full: pantalla completa con feed vertical paginado estilo TikTok.
 */
export default function MobileTourSheet({
  containerHeight,
  topInset = 0,
  mode,
  onModeChange,
  peekHeight = PEEK_HEIGHT,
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
}) {
  const reducedMotion = useReducedMotion();
  const maxHeight = Math.max(containerHeight || 640, peekHeight + 120);
  const isFull = mode === SHEET_MODES.FULL;
  const isCollapsed = mode === SHEET_MODES.COLLAPSED;

  const heightValue = useSharedValue(targetHeightForMode(mode, maxHeight, peekHeight));
  const dragStartHeight = useRef(targetHeightForMode(mode, maxHeight, peekHeight));
  const latestRef = useRef({ mode, maxHeight, peekHeight, onModeChange, reducedMotion });
  const measured = useRef({ header: 0, content: 0 });
  const [panHandlers, setPanHandlers] = useState({});

  useEffect(() => {
    latestRef.current = { mode, maxHeight, peekHeight, onModeChange, reducedMotion };
  }, [mode, maxHeight, peekHeight, onModeChange, reducedMotion]);

  useEffect(() => {
    const target = targetHeightForMode(mode, maxHeight, peekHeight);
    heightValue.set(reducedMotion ? withTiming(target, { duration: 1 }) : withSpring(target, SPRING_CONFIG));
  }, [mode, maxHeight, peekHeight, reducedMotion, heightValue]);

  useEffect(() => {
    const responder = PanResponder.create({
      onStartShouldSetPanResponder: () => false,
      onMoveShouldSetPanResponder: (_, g) => Math.abs(g.dy) > 6 && Math.abs(g.dy) > Math.abs(g.dx),
      onPanResponderGrant: () => {
        const { mode: currentMode, maxHeight: currentMax, peekHeight: peek } = latestRef.current;
        dragStartHeight.current = targetHeightForMode(currentMode, currentMax, peek);
      },
      onPanResponderMove: (_, g) => {
        const { maxHeight: currentMax } = latestRef.current;
        heightValue.set(clampSheetHeight(dragStartHeight.current - g.dy, COLLAPSED_HEIGHT, currentMax));
      },
      onPanResponderRelease: (_, g) => {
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
          const target = targetHeightForMode(currentMode, currentMax, peek);
          heightValue.set(reduce ? withTiming(target, { duration: 1 }) : withSpring(target, SPRING_CONFIG));
        } else {
          notify(nextMode);
        }
      },
      onPanResponderTerminate: () => {
        const { mode: currentMode, maxHeight: currentMax, peekHeight: peek, reducedMotion: reduce } = latestRef.current;
        const target = targetHeightForMode(currentMode, currentMax, peek);
        heightValue.set(reduce ? withTiming(target, { duration: 1 }) : withSpring(target, SPRING_CONFIG));
      },
    });
    setPanHandlers(responder.panHandlers);
  }, [heightValue]);

  const animatedSheetStyle = useAnimatedStyle(() => ({
    height: heightValue.value,
  }));

  // En "peek" el panel mide lo que su contenido (letra grande, avisos...), sin hueco debajo.
  // El mínimo evita que se encoja mientras la lista está vacía.
  function measure(part, event) {
    if (mode !== SHEET_MODES.PEEK) return;
    measured.current[part] = event.nativeEvent.layout.height;
    const { header, content } = measured.current;
    if (header && content) onPeekHeight?.(Math.max(PEEK_HEIGHT, Math.ceil(header + content)));
  }

  function cycleHandle() {
    if (isCollapsed) onModeChange(SHEET_MODES.PEEK);
    else if (isFull) onModeChange(SHEET_MODES.PEEK);
    else onModeChange(SHEET_MODES.FULL);
  }

  const iconColor = isFull ? colors.white : colors.ink;
  const iconBack = isFull ? 'rgba(255,255,255,0.16)' : colors.mist;

  return (
    <Animated.View
      style={[
        styles.sheet,
        {
          borderTopLeftRadius: isFull ? 0 : 24,
          borderTopRightRadius: isFull ? 0 : 24,
          backgroundColor: isFull ? colors.sky : colors.surface,
          zIndex: isFull ? 10 : 4,
        },
        animatedSheetStyle,
      ]}
    >
      <View
        {...panHandlers}
        onLayout={(e) => measure('header', e)}
        style={[
          styles.dragArea,
          isFull && { paddingTop: topInset + 6, backgroundColor: colors.sky },
          isWeb && styles.webDrag,
        ]}
      >
        <Pressable
          role="button"
          accessibilityLabel={
            isCollapsed ? tr('Mostrar tours') : isFull ? tr('Volver al mapa') : tr('Ver tours a pantalla completa')
          }
          onPress={cycleHandle}
          style={styles.handleTouch}
        >
          <View style={[styles.handleBar, isFull && styles.handleBarFull]} />
        </Pressable>

        <View style={[styles.headerRow, isCollapsed && styles.headerRowCollapsed]}>
          <View style={styles.titleBlock}>
            <T
              variant={isCollapsed ? 'strong' : 'heading'}
              aria-level={1}
              numberOfLines={1}
              accessibilityLiveRegion="polite"
              style={isFull ? styles.textWhite : undefined}
            >
              {title}
            </T>
            {!!subtitle && !isCollapsed && (
              <T variant="small" color="soft" numberOfLines={1} style={isFull ? styles.textWhiteSoft : undefined}>
                {subtitle}
              </T>
            )}
            {!!subtitle && isCollapsed && (
              <T variant="small" color="soft" numberOfLines={1}>
                {` · ${subtitle}`}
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
          {emptyContent ? (
            <View onLayout={(e) => measure('content', e)} style={isFull && styles.emptyFull}>{emptyContent}</View>
          ) : isFull ? (
            <TikTokTourFeed
              tours={tours}
              selectedId={selectedId}
              onSelect={onSelect}
              onShowOnMap={(tourId) => {
                onSelect(tourId);
                onModeChange(SHEET_MODES.PEEK);
              }}
            />
          ) : (
            <View onLayout={(e) => measure('content', e)}>{carouselContent}</View>
          )}
        </View>
      )}
    </Animated.View>
  );
}

/**
 * Feed vertical paginado a pantalla completa: cada tour ocupa todo el alto disponible
 * y se puede pasar con el dedo hacia arriba o abajo como en TikTok.
 */
function TikTokTourFeed({ tours, selectedId, onSelect, onShowOnMap }) {
  const [feedHeight, setFeedHeight] = useState(0);
  const listRef = useRef(null);
  const shownRef = useRef(null);
  const settleRef = useRef(null);
  const initializedRef = useRef(false);

  useEffect(() => {
    if (feedHeight <= 0 || initializedRef.current) return;
    initializedRef.current = true;
    const index = tours.findIndex((t) => t.id === selectedId);
    if (index > 0) {
      shownRef.current = selectedId;
      requestAnimationFrame(() => {
        listRef.current?.scrollToOffset({ offset: index * feedHeight, animated: false });
      });
    } else if (tours[0]) {
      shownRef.current = tours[0].id;
    }
  }, [feedHeight, tours, selectedId]);

  useEffect(() => () => clearTimeout(settleRef.current), []);

  function onScroll(event) {
    if (feedHeight <= 0) return;
    const { y } = event.nativeEvent.contentOffset;
    clearTimeout(settleRef.current);
    // La web no emite momentumScrollEnd con fiabilidad; esperamos a que el scroll se detenga.
    settleRef.current = setTimeout(() => {
      const index = Math.max(0, Math.min(tours.length - 1, Math.round(y / feedHeight)));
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
          ref={listRef}
          data={tours}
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
function useMorePhotos(tour) {
  const [urls, setUrls] = useState(() => (recallFullTour(tour.id) ?? tour).imageUrls);

  useEffect(() => {
    if (recallFullTour(tour.id)) return undefined;
    let current = true;
    getTourQuietly(tour.id).then(
      (full) => {
        rememberTours([full]);
        if (current) setUrls(full.imageUrls);
      },
      () => {}
    );
    return () => {
      current = false;
    };
  }, [tour.id]);

  return (urls ?? []).slice(1).map((url) => imageUrl(url, 'media')).filter(Boolean);
}

function TourReelItem({ tour, index, total, height, onShowOnMap }) {
  const { width } = useLayout();
  const more = useMorePhotos(tour);
  const [photo, setPhoto] = useState(0); // la foto que se ve
  const firstCategory = tour.categories?.[0];
  const meta = [tourFacts(tour), tour.authorUsername && `@${tour.authorUsername}`].filter(Boolean).join(' · ');

  return (
    <View style={[styles.reelItem, { height }]}>
      <ScrollView
        horizontal
        pagingEnabled
        scrollEnabled={more.length > 0}
        bounces={false}
        showsHorizontalScrollIndicator={false}
        scrollEventThrottle={32}
        onScroll={(e) => setPhoto(Math.max(0, Math.min(more.length, Math.round(e.nativeEvent.contentOffset.x / width))))}
        style={StyleSheet.absoluteFill}
      >
        <TourCover tour={tour} photoSize="media" style={{ width, height }} />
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
          <LinearGradient id={`reel-top-${tour.id}`} x1="0" y1="0" x2="0" y2="1">
            <Stop offset="0" stopColor="#000000" stopOpacity="0.58" />
            <Stop offset="1" stopColor="#000000" stopOpacity="0" />
          </LinearGradient>
          <LinearGradient id={`reel-bottom-${tour.id}`} x1="0" y1="0" x2="0" y2="1">
            <Stop offset="0" stopColor="#000000" stopOpacity="0" />
            <Stop offset="0.45" stopColor="#000000" stopOpacity="0.52" />
            <Stop offset="1" stopColor="#000000" stopOpacity="0.88" />
          </LinearGradient>
        </Defs>
        <Rect x="0" y="0" width="100" height="24" fill={`url(#reel-top-${tour.id})`} />
        <Rect x="0" y="42" width="100" height="58" fill={`url(#reel-bottom-${tour.id})`} />
      </Svg>

      {/* Los textos dejan pasar el dedo: así se puede deslizar la foto también desde encima de ellos. */}
      <View style={styles.reelTop} pointerEvents="none">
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

      <View style={styles.reelBottom} pointerEvents="box-none">
        <View style={styles.reelInfo} pointerEvents="none">
          {more.length > 0 && (
            <View role="img" accessibilityLabel={tr('Foto {n} de {name}', { n: photo + 1, name: more.length + 1 })} style={styles.dots}>
              {[tour.id, ...more].map((key, i) => (
                <View key={key} style={[styles.dot, i === photo && styles.dotOn]} />
              ))}
            </View>
          )}
          <T variant="title" numberOfLines={3} style={styles.reelTitle}>{tour.name}</T>
          {!!meta && <T variant="small" numberOfLines={1} style={styles.reelMeta}>{meta}</T>}
          {!!tour.description && (
            <T variant="body" numberOfLines={3} style={styles.reelDesc}>{tour.description}</T>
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

        {index === 0 && total > 1 && (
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
    bottom: 0,
    overflow: 'hidden',
    ...shadow,
  },
  dragArea: {
    paddingHorizontal: 16,
    paddingBottom: 6,
  },
  webDrag: {
    userSelect: 'none',
    touchAction: 'none',
  },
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
  emptyFull: {
    flex: 1,
    justifyContent: 'center',
    backgroundColor: colors.surface,
    borderTopLeftRadius: 20,
    borderTopRightRadius: 20,
  },
  feedContainer: {
    flex: 1,
    backgroundColor: colors.sky,
  },
  reelItem: {
    width: '100%',
    overflow: 'hidden',
    backgroundColor: colors.sky,
    justifyContent: 'space-between',
  },
  reelTop: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    paddingHorizontal: 18,
    paddingTop: 14,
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
    paddingHorizontal: 20,
    paddingBottom: 22,
    gap: 14,
  },
  reelInfo: {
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
