import { Image } from 'expo-image';
import { router } from 'expo-router';
import { useMemo, useState } from 'react';
import { StyleSheet, View } from 'react-native';
import Svg, { Circle, Path } from 'react-native-svg';
import { imageUrl } from '../api';
import { formatDistance, formatMinutes, formatPrice, plural } from '../format';
import { colors, fonts, radius, shadowSmall } from '../theme';
import RouteSketch, { sketchPoints } from './RouteSketch';
import { T, Touch } from './ui';

export const openTour = (id) => router.push({ pathname: '/tour/[id]', params: { id } });

// Colores para los tours sin foto: cálidos y apagados, para que no parezcan huecos vacíos.
const COVER_COLORS = ['#C9744A', '#3E7C8C', '#2C6E9B', '#B5894A', '#6B8E5A', '#8C5A7A', '#4F6D8F', '#A0604A'];

/** El mismo tour siempre saca el mismo color: sale de su id. */
function coverColor(id) {
  let hash = 0;
  for (const char of String(id)) hash = (hash * 31 + char.charCodeAt(0)) >>> 0;
  return COVER_COLORS[hash % COVER_COLORS.length];
}

/**
 * Portada: la foto. Sin foto, un color propio del tour con su ruta dibujada en blanco o, si no tiene
 * varias paradas, un paisaje sencillo.
 */
export function TourCover({ tour, style, children, sketchKey }) {
  const [size, setSize] = useState(null);
  const photo = imageUrl(tour.imageUrls?.[0]);
  const points = useMemo(
    () => (tour.stops?.length > 1 ? sketchPoints(tour.stops) : null),
    [tour.stops]
  );
  const back = coverColor(tour.id);
  return (
    <View
      style={[styles.cover, !photo && { backgroundColor: back }, style]}
      onLayout={(e) => setSize(e.nativeEvent.layout)}
    >
      {!photo && !points && (
        <Svg style={StyleSheet.absoluteFill} viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden>
          <Path d="M0 72 Q30 54 56 68 T100 62 V100 H0 Z" fill="rgba(255,255,255,0.2)" />
          <Path
            d="M14 84 C28 62 44 74 56 52 S80 30 88 22"
            stroke={colors.white}
            strokeWidth={1.6}
            strokeDasharray="0.5 4"
            strokeLinecap="round"
            fill="none"
          />
          <Circle cx={88} cy={22} r={2.6} fill={colors.white} />
        </Svg>
      )}
      {photo && (
        <Image
          source={photo}
          style={StyleSheet.absoluteFill}
          contentFit="cover"
          transition={250}
          alt=""
          recyclingKey={photo}
        />
      )}
      {!photo && points && size && (
        <RouteSketch
          points={points}
          width={size.width}
          height={size.height}
          padding={Math.min(size.width, size.height) * 0.18}
          strokeWidth={6}
          dot={8}
          playKey={sketchKey}
          color={colors.white}
          dotFill={back}
        />
      )}
      {photo && points && size?.width > 180 && (
        <View style={styles.badge}>
          <RouteSketch points={points} width={60} height={60} padding={11} strokeWidth={3} dot={3} playKey={sketchKey} />
        </View>
      )}
      {children}
    </View>
  );
}

/** Los datos cortos de un tour: "2 h 30 min · 5 paradas · a 1,2 km". */
export function tourFacts(tour) {
  return [
    formatMinutes(tour.durationMinutes),
    tour.stops?.length > 1 && plural(tour.stops.length, 'parada'),
    tour.distanceMeters !== undefined && `a ${formatDistance(tour.distanceMeters)}`,
  ]
    .filter(Boolean)
    .join(' · ');
}

/**
 * Tarjeta de un tour. Al pasar el ratón la ruta se vuelve a trazar y, con "onHover", la pantalla
 * puede señalar el mismo tour en el mapa. "row" la pone en horizontal, para sitios estrechos.
 */
export default function TourCard({ tour, row, onHover, highlighted }) {
  const [plays, setPlays] = useState(0);
  return (
    <Touch
      role="link"
      onPress={() => openTour(tour.id)}
      accessibilityLabel={`${tour.name}, ${formatPrice(tour.price)}`}
      scale={0.985}
      onHoverIn={() => {
        setPlays((n) => n + 1);
        onHover?.(tour.id);
      }}
      onHoverOut={() => onHover?.(null)}
      style={[styles.card, row && styles.cardRow]}
    >
      <TourCover
        tour={tour}
        sketchKey={plays}
        style={[row ? styles.coverRow : styles.coverTall, highlighted && styles.highlighted]}
      >
        {tour.promoted && !row && (
          <View style={styles.promoted}>
            <T variant="small" style={styles.promotedText}>Promocionado</T>
          </View>
        )}
      </TourCover>
      <View style={[styles.info, row && styles.infoRow]}>
        <T variant="strong" numberOfLines={row ? 1 : 2} style={styles.name}>{tour.name}</T>
        <T variant="small" color="soft" numberOfLines={1}>
          {[tourFacts(tour), !row && tour.authorUsername && `@${tour.authorUsername}`].filter(Boolean).join(' · ')}
        </T>
        <T variant="small" style={styles.price}>
          {Number(tour.price) > 0 ? (
            <>
              Desde <T variant="small" style={styles.priceValue}>{formatPrice(tour.price)}</T> por persona
            </>
          ) : (
            <T variant="small" style={styles.priceValue}>{formatPrice(tour.price)}</T>
          )}
        </T>
      </View>
    </Touch>
  );
}

const styles = StyleSheet.create({
  card: { borderRadius: radius.lg, backgroundColor: colors.white },
  cardRow: { flexDirection: 'row', gap: 12, borderRadius: radius.md, ...shadowSmall },
  highlighted: { boxShadow: `0 0 0 3px ${colors.white}, 0 0 0 6px ${colors.primary}` },
  cover: { overflow: 'hidden', backgroundColor: colors.tint },
  coverTall: { aspectRatio: 1, borderRadius: radius.lg },
  coverRow: {
    width: 112,
    minHeight: 112,
    borderTopLeftRadius: radius.md,
    borderBottomLeftRadius: radius.md,
  },
  badge: {
    position: 'absolute',
    left: 10,
    bottom: 10,
    borderRadius: radius.md,
    backgroundColor: colors.white,
    ...shadowSmall,
  },
  promoted: {
    position: 'absolute',
    top: 12,
    left: 12,
    paddingHorizontal: 11,
    paddingVertical: 5,
    borderRadius: radius.full,
    backgroundColor: colors.white,
    ...shadowSmall,
  },
  promotedText: { fontFamily: fonts.display, fontSize: 13, lineHeight: 17 },
  info: { gap: 2, paddingTop: 12 },
  infoRow: { flex: 1, minWidth: 0, justifyContent: 'center', paddingVertical: 10, paddingRight: 12 },
  name: { fontSize: 15, lineHeight: 21 },
  price: { marginTop: 4 },
  priceValue: { fontFamily: fonts.display, textDecorationLine: 'underline' },
});
