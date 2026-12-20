import { Image } from 'expo-image';
import { router } from 'expo-router';
import { useMemo, useState } from 'react';
import { StyleSheet, View } from 'react-native';
import { imageUrl } from '../api';
import { formatDistance, formatMinutes, formatPrice, plural } from '../format';
import { colors, radius, shadowSmall } from '../theme';
import RouteSketch, { sketchPoints } from './RouteSketch';
import { T, Touch } from './ui';

export const openTour = (id) => router.push({ pathname: '/tour/[id]', params: { id } });

/** Portada: la foto, o el dibujo de la ruta en grande si el tour no tiene fotos. */
export function TourCover({ tour, style, children, sketchKey }) {
  const [size, setSize] = useState(null);
  const photo = imageUrl(tour.imageUrls?.[0]);
  const points = useMemo(
    () => (tour.stops?.length > 1 ? sketchPoints(tour.stops) : null),
    [tour.stops]
  );
  return (
    <View style={[styles.cover, style]} onLayout={(e) => setSize(e.nativeEvent.layout)}>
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
            <T variant="small" style={{ fontSize: 13, lineHeight: 18 }}>Promocionado</T>
          </View>
        )}
      </TourCover>
      <View style={[styles.info, row && styles.infoRow]}>
        <T variant="strong" numberOfLines={2}>{tour.name}</T>
        <T variant="small" color="soft" numberOfLines={1}>{tourFacts(tour)}</T>
        <View style={styles.bottom}>
          {tour.authorUsername && !row ? (
            <T variant="small" color="soft" numberOfLines={1} style={{ flexShrink: 1 }}>
              @{tour.authorUsername}
            </T>
          ) : (
            <View />
          )}
          <T variant="small" color="soft">
            <T variant="strong">{formatPrice(tour.price)}</T>
            {Number(tour.price) > 0 && ' por persona'}
          </T>
        </View>
      </View>
    </Touch>
  );
}

const styles = StyleSheet.create({
  card: { borderRadius: radius.lg, backgroundColor: colors.white },
  cardRow: { flexDirection: 'row', gap: 12, borderRadius: radius.md, ...shadowSmall },
  highlighted: { boxShadow: `0 0 0 3px ${colors.white}, 0 0 0 6px ${colors.sea}` },
  cover: { overflow: 'hidden', backgroundColor: colors.seaTint },
  coverTall: { aspectRatio: 4 / 3, borderRadius: radius.lg },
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
    paddingHorizontal: 10,
    paddingVertical: 4,
    borderRadius: radius.full,
    backgroundColor: colors.white,
  },
  info: { gap: 3, paddingTop: 12 },
  infoRow: { flex: 1, minWidth: 0, justifyContent: 'center', paddingVertical: 10, paddingRight: 12 },
  bottom: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'baseline',
    gap: 12,
    marginTop: 4,
  },
});
