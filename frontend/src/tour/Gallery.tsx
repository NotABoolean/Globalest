import { Image } from 'expo-image';
import { useRef, useState, type ComponentRef } from 'react';
import { ScrollView, StyleSheet, View, type ViewStyle } from 'react-native';
import { imageUrl } from '../api';
import { TourCover } from '../components/TourCard';
import { IconButton, T } from '../components/ui';
import { tr } from '../i18n';
import { colors, radius, useLayout } from '../theme';

/** Las fotos del tour, una tras otra. Se pasan con el dedo, con la rueda o con las flechas. */
export default function Gallery({
  tour,
  rounded,
}: {
  tour: {
    name: string;
    id?: string;
    imageUrls?: readonly string[];
    stops?: readonly { latitude: number | string; longitude: number | string }[];
  };
  rounded?: boolean;
}) {
  const { wide, medium } = useLayout();
  const [width, setWidth] = useState(0);
  const [index, setIndex] = useState(0);
  const scroll = useRef<ComponentRef<typeof ScrollView>>(null);
  // En el móvil basta la copia media. En el ordenador la foto ocupa más de lo que mide esa copia.
  const photos = (tour.imageUrls ?? [])
    .map((url) => imageUrl(url, wide ? undefined : 'media'))
    .filter((u): u is string => Boolean(u));
  const height = wide ? 440 : medium ? 380 : 300;
  const shape: ViewStyle = { height, borderRadius: rounded ? radius.lg : 0, overflow: 'hidden' };

  // Sin fotos, la portada es el dibujo de la ruta. Con una sola, no hace falta carrusel.
  if (photos.length < 2) return <TourCover tour={tour} photoSize={wide ? null : 'media'} style={shape} />;

  const goTo = (next: number) => scroll.current?.scrollTo({ x: next * width, animated: true });

  return (
    <View style={[shape, { backgroundColor: colors.tint }]} onLayout={(e) => setWidth(e.nativeEvent.layout.width)}>
      <ScrollView
        ref={scroll}
        horizontal
        pagingEnabled
        showsHorizontalScrollIndicator={false}
        scrollEventThrottle={32}
        onScroll={(e) => width && setIndex(Math.round(e.nativeEvent.contentOffset.x / width))}
      >
        {photos.map((photo, i) => (
          <Image
            key={photo}
            source={photo}
            style={{ width, height }}
            contentFit="cover"
            transition={250}
            alt={tr('Foto {n} de {name}', { n: i + 1, name: tour.name })}
          />
        ))}
      </ScrollView>
      <View style={styles.controls}>
        {wide && (
          <IconButton name="chevron-left" label={tr('Foto anterior')} back={colors.surface} disabled={index === 0} onPress={() => goTo(index - 1)} />
        )}
        <View style={styles.count}>
          <T variant="small" color="white">{index + 1} / {photos.length}</T>
        </View>
        {wide && (
          <IconButton name="chevron-right" label={tr('Foto siguiente')} back={colors.surface} disabled={index === photos.length - 1} onPress={() => goTo(index + 1)} />
        )}
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  controls: {
    position: 'absolute',
    right: 16,
    bottom: 16,
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
  },
  count: {
    paddingHorizontal: 12,
    paddingVertical: 5,
    borderRadius: radius.full,
    backgroundColor: 'rgba(0, 0, 0, 0.65)',
  },
});
