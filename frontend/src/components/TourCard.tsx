import { Image } from 'expo-image';
import { router } from 'expo-router';
import { useMemo, useState, type ReactNode } from 'react';
import { StyleSheet, View, type StyleProp, type ViewStyle } from 'react-native';
import Svg, { Circle, Path } from 'react-native-svg';
import { imageUrl, type PhotoSize } from '../api';
import { formatMinutes, formatPrice, plural } from '../format';
import { tr } from '../i18n';
import { colors, fonts, radius, ring, shadowSmall } from '../theme';
import RouteSketch, { sketchPoints } from './RouteSketch';
import { T, Touch } from './ui';

type CoverStop = { latitude: number | string; longitude: number | string };
type CoverTour = {
  id?: string;
  imageUrls?: readonly string[];
  stops?: readonly CoverStop[];
};
type CardTour = CoverTour & {
  name: string;
  price: number | string;
  durationMinutes: number | string;
  promoted?: boolean;
  authorUsername?: string | null;
};

export const openTour = (id: string) => router.push({ pathname: '/tour/[id]', params: { id } });

// Colores para los tours sin foto: granates y grises, para que no parezcan huecos vacíos. Encima va una
// ruta en blanco, así que ninguno es claro.
const COVER_COLORS = ['#7B1126', '#3A3A3A', '#94485A', '#6E6E6E', '#5C2A35', '#1F1F1F', '#A8455A', '#57494C'];

/** El mismo tour siempre saca el mismo color: sale de su id. */
function coverColor(id?: string): string {
  let hash = 0;
  for (const char of String(id)) hash = (hash * 31 + char.charCodeAt(0)) >>> 0;
  return COVER_COLORS[hash % COVER_COLORS.length];
}

/**
 * Portada: la foto. Sin foto, un color propio del tour con su ruta dibujada en blanco o, si no tiene
 * varias paradas, un paisaje sencillo. "photoSize" es 'mini' para portadas pequeñas. "preview" es para la
 * pantalla completa: enseña esa copia pequeña mientras llega la grande y quita el dibujo de la ruta, que quedaría
 * debajo del texto.
 */
export function TourCover({
  tour,
  style,
  children,
  sketchKey,
  photoSize = 'media',
  preview,
}: {
  tour: CoverTour;
  style?: StyleProp<ViewStyle>;
  children?: ReactNode;
  sketchKey?: number;
  photoSize?: PhotoSize | null;
  preview?: boolean;
}) {
  const [size, setSize] = useState<{ width: number; height: number } | null>(null);
  const photo = imageUrl(tour.imageUrls?.[0], photoSize ?? undefined);
  const points = useMemo(
    () => (tour.stops && tour.stops.length > 1 ? sketchPoints(tour.stops) : null),
    [tour.stops],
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
          placeholder={preview ? imageUrl(tour.imageUrls?.[0], 'mini') : null}
          placeholderContentFit="cover"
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
      {photo && points && !preview && size && size.width > 180 && (
        <View style={styles.badge}>
          <RouteSketch points={points} width={60} height={60} padding={11} strokeWidth={3} dot={3} playKey={sketchKey} />
        </View>
      )}
      {children}
    </View>
  );
}

/** Los datos cortos de un tour: "2 h 30 min · 5 paradas". */
export function tourFacts(tour: { durationMinutes: number | string; stops?: readonly unknown[] }): string {
  return [
    formatMinutes(tour.durationMinutes),
    tour.stops && tour.stops.length > 1 && plural(tour.stops.length, 'parada'),
  ]
    .filter(Boolean)
    .join(' · ');
}

/**
 * Tarjeta de un tour. Al pasar el ratón la ruta se vuelve a trazar y, con "onHover", la pantalla
 * puede señalar el mismo tour en el mapa. "row" la pone en horizontal, para sitios estrechos.
 */
export default function TourCard({
  tour,
  row,
  onHover,
  highlighted,
}: {
  tour: CardTour;
  row?: boolean;
  onHover?: (id: string | null) => void;
  highlighted?: boolean;
}) {
  const [plays, setPlays] = useState(0);
  return (
    <Touch
      role="link"
      onPress={() => {
        if (tour.id) openTour(tour.id);
      }}
      accessibilityLabel={`${tour.name}, ${formatPrice(tour.price)}`}
      scale={0.985}
      onHoverIn={() => {
        setPlays((n) => n + 1);
        onHover?.(tour.id ?? null);
      }}
      onHoverOut={() => onHover?.(null)}
      style={[styles.card, row && styles.cardRow]}
    >
      <TourCover
        tour={tour}
        photoSize={row ? 'mini' : 'media'}
        sketchKey={plays}
        style={[row ? styles.coverRow : styles.coverTall, highlighted && styles.highlighted]}
      >
        {tour.promoted && !row && (
          <View style={styles.promoted}>
            <T variant="small" style={styles.promotedText}>{tr('Promocionado')}</T>
          </View>
        )}
      </TourCover>
      <View style={[styles.info, row && styles.infoRow]}>
        <T variant="strong" numberOfLines={2} style={styles.name}>{tour.name}</T>
        <T variant="small" color="soft" numberOfLines={1}>
          {[tourFacts(tour), !row && tour.authorUsername && `@${tour.authorUsername}`].filter(Boolean).join(' · ')}
        </T>
        <T variant="small" style={styles.price}>
          {Number(tour.price) > 0 ? (
            <>
              {tr('Desde')} <T variant="small" style={styles.priceValue}>{formatPrice(tour.price)}</T>
              {!row && ` ${tr('por persona')}`}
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
  card: { borderRadius: radius.lg },
  cardRow: { flexDirection: 'row', gap: 12, borderRadius: radius.md, backgroundColor: colors.surface, ...shadowSmall },
  highlighted: { boxShadow: [ring(3, colors.page), ring(6, colors.primary)] },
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
    backgroundColor: colors.surface,
    ...shadowSmall,
  },
  promoted: {
    position: 'absolute',
    top: 12,
    left: 12,
    paddingHorizontal: 11,
    paddingVertical: 5,
    borderRadius: radius.full,
    backgroundColor: colors.surface,
    ...shadowSmall,
  },
  promotedText: { fontFamily: fonts.display, fontSize: 13, lineHeight: 17 },
  info: { gap: 2, paddingTop: 12 },
  infoRow: { flex: 1, minWidth: 0, justifyContent: 'center', paddingVertical: 10, paddingRight: 12 },
  name: { fontSize: 15, lineHeight: 21 },
  price: { marginTop: 4 },
  priceValue: { fontFamily: fonts.display, textDecorationLine: 'underline' },
});
