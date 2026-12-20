import { Image } from 'expo-image';
import { useRef, useState } from 'react';
import { ScrollView, StyleSheet, View } from 'react-native';
import { imageUrl } from '../api';
import { TourCover } from '../components/TourCard';
import { IconButton, T } from '../components/ui';
import { colors, radius, useLayout } from '../theme';

/** Las fotos del tour, una tras otra. Se pasan con el dedo, con la rueda o con las flechas. */
export default function Gallery({ tour, rounded }) {
  const { wide, medium } = useLayout();
  const [width, setWidth] = useState(0);
  const [index, setIndex] = useState(0);
  const scroll = useRef(null);
  const photos = (tour.imageUrls ?? []).map(imageUrl);
  const height = wide ? 440 : medium ? 380 : 300;
  const shape = { height, borderRadius: rounded ? radius.lg : 0, overflow: 'hidden' };

  // Sin fotos, la portada es el dibujo de la ruta. Con una sola, no hace falta carrusel.
  if (photos.length < 2) return <TourCover tour={tour} style={shape} />;

  const goTo = (next) => scroll.current?.scrollTo({ x: next * width, animated: true });

  return (
    <View style={[shape, { backgroundColor: colors.seaTint }]} onLayout={(e) => setWidth(e.nativeEvent.layout.width)}>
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
            alt={`Foto ${i + 1} de ${tour.name}`}
          />
        ))}
      </ScrollView>
      <View style={styles.controls}>
        {wide && (
          <IconButton name="chevron-left" label="Foto anterior" back={colors.white} disabled={index === 0} onPress={() => goTo(index - 1)} />
        )}
        <View style={styles.count}>
          <T variant="small" color="white">{index + 1} / {photos.length}</T>
        </View>
        {wide && (
          <IconButton name="chevron-right" label="Foto siguiente" back={colors.white} disabled={index === photos.length - 1} onPress={() => goTo(index + 1)} />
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
    backgroundColor: 'rgba(14, 42, 51, 0.75)',
  },
});
