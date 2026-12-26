import { Link, router, useLocalSearchParams } from 'expo-router';
import { useEffect, useState } from 'react';
import { Modal, Pressable, ScrollView, StyleSheet, View } from 'react-native';
import Animated, { FadeIn } from 'react-native-reanimated';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { getOccurrences, getReviews, getTour } from '../../api';
import Avatar from '../../components/Avatar';
import { TopBar } from '../../components/NavBar';
import { Skeleton } from '../../components/Skeleton';
import StatusScrim, { usePast } from '../../components/StatusScrim';
import { Button, Empty, Icon, IconButton, LoadError, T } from '../../components/ui';
import { categoryName, formatDecimal, formatMinutes, formatPrice, plural } from '../../format';
import { tr } from '../../i18n';
import { useSession } from '../../session';
import SeoHead from '../../seo/SeoHead';
import { colors, MAX_WIDTH, radius, shadow, useLayout } from '../../theme';
import { useToast } from '../../toast';
import BookingPanel from '../../tour/BookingPanel';
import Dates from '../../tour/Dates';
import Gallery from '../../tour/Gallery';
import Reviews, { Stars } from '../../tour/Reviews';
import RouteSection from '../../tour/RouteSection';
import { recallTour, rememberTours } from '../../tourCache';

// Filtra identificadores malformados en la ruta /tour/<id> antes de llamar al backend.
const SAFE_ID_PATTERN = /^[0-9a-fA-F-]{8,64}$/;

/** "key" crea una ficha nueva por cada tour: así nunca se mezclan los datos de dos. */
export default function TourScreen() {
  const params = useLocalSearchParams();
  const rawId = Array.isArray(params.id) ? params.id[0] : params.id;
  const id = typeof rawId === 'string' && SAFE_ID_PATTERN.test(rawId) ? rawId : null;
  if (!id) {
    return (
      <View style={styles.screen}>
        <Empty
          icon="map-pin"
          title={tr('Dirección de tour no válida')}
          text={tr('El enlace que has abierto no corresponde a un tour válido.')}
          action={<Button title={tr('Explorar tours')} onPress={() => router.replace('/')} />}
        />
      </View>
    );
  }
  const rawSalida = Array.isArray(params.salida) ? params.salida[0] : params.salida;
  const initialDepartureId = typeof rawSalida === 'string' && SAFE_ID_PATTERN.test(rawSalida) ? rawSalida : null;
  const rawPlazas = Number(Array.isArray(params.plazas) ? params.plazas[0] : params.plazas);
  const initialSeats = Number.isInteger(rawPlazas) && rawPlazas >= 1 && rawPlazas <= 50 ? rawPlazas : 1;
  return <TourPage key={id} id={id} initialDepartureId={initialDepartureId} initialSeats={initialSeats} />;
}

const goBack = () => (router.canGoBack() ? router.back() : router.replace('/'));

/**
 * La ficha de un tour. Se abre al momento con lo que ya sabía la tarjeta y, mientras, pide al backend
 * los datos completos, las fechas y las reseñas.
 */
function TourPage({ id, initialDepartureId, initialSeats }) {
  const { wide, gutter } = useLayout();
  const insets = useSafeAreaInsets();
  const { user } = useSession();
  const toast = useToast();
  // Arranque inmediato con los datos que ya traía la tarjeta (recallTour). En paralelo se piden la
  // ficha completa, las salidas y las opiniones para no esperar en cadena.
  const [tour, setTour] = useState(() => recallTour(id));
  const [dates, setDates] = useState(null);
  const [reviews, setReviews] = useState(null);
  const [failure, setFailure] = useState(null);
  const [datesFailed, setDatesFailed] = useState(false);
  const [reviewsFailed, setReviewsFailed] = useState(false);
  const { past, onScroll } = usePast(260); // lo que miden las fotos en el móvil, menos la franja
  const [departureId, setDepartureId] = useState(initialDepartureId); // salida elegida para reservar
  const [booking, setBooking] = useState(false); // panel de reserva abierto (solo en móvil)

  useEffect(() => {
    let current = true;
    const ifCurrent = (save) => (value) => current && save(value);
    getTour(id).then(
      ifCurrent((fresh) => {
        rememberTours([fresh]);
        setTour(fresh);
      }),
      ifCurrent(setFailure)
    );
    // Fechas y reseñas fallan de forma independiente: una nunca oculta la otra.
    getOccurrences(id).then(
      ifCurrent((list) => {
        setDates(list);
        setDatesFailed(false);
      }),
      ifCurrent((err) => {
        setDatesFailed(true);
        toast(err);
      })
    );
    getReviews(id).then(
      ifCurrent((summary) => {
        setReviews(summary);
        setReviewsFailed(false);
      }),
      ifCurrent((err) => {
        setReviewsFailed(true);
        toast(err);
      })
    );
    return () => {
      current = false;
    };
  }, [id, toast]);

  const retryDates = () => {
    setDatesFailed(false);
    getOccurrences(id).then(setDates, (err) => {
      setDatesFailed(true);
      toast(err);
    });
  };
  const retryReviews = () => {
    setReviewsFailed(false);
    getReviews(id).then(setReviews, (err) => {
      setReviewsFailed(true);
      toast(err);
    });
  };

  const retryTour = () => {
    setFailure(null);
    getTour(id).then((fresh) => {
      rememberTours([fresh]);
      setTour(fresh);
    }, setFailure);
    retryDates();
    retryReviews();
  };

  if (!tour) {
    return (
      <View style={styles.screen}>
        {wide && <TopBar />}
        {failure ? (
          <View style={{ paddingTop: insets.top + 40 }}>
            <Empty
              icon="map-pin"
              title={failure.status === 404 ? tr('Este tour ya no existe') : tr('No hemos podido abrir el tour')}
              text={failure.status === 404 ? tr('Puede que su autor lo haya retirado.') : failure.message}
              action={
                failure.status === 404 ? (
                  <Button title={tr('Explorar tours')} onPress={() => router.replace('/')} />
                ) : (
                  <Button title={tr('Reintentar')} onPress={retryTour} />
                )
              }
            />
          </View>
        ) : (
          <Loading gutter={gutter} />
        )}
      </View>
    );
  }

  const isAuthor = !!user && user.id === tour.authorId;
  const panel = {
    tour,
    dates,
    selectedId: departureId,
    initialSeats,
    onSelect: setDepartureId,
    // Tras reservar, las plazas libres han cambiado. Si falla, se queda lo que había.
    onChanged: () => getOccurrences(id).then(setDates, () => {}),
  };
  const tourJsonLd = {
    '@context': 'https://schema.org',
    '@type': 'TouristTrip',
    name: tour.name,
    description: tour.description,
    offers: { '@type': 'Offer', price: tour.price, priceCurrency: 'EUR' },
  };
  const back = (
    <IconButton name="arrow-left" label={tr('Volver')} back={colors.surface} onPress={goBack} style={styles.floating} />
  );

  return (
    <View style={styles.screen}>
      <SeoHead
        title={tour.name}
        description={tour.description}
        image={tour.imageUrls?.[0]}
        jsonLd={tourJsonLd}
      />
      {wide && <TopBar />}
      <ScrollView
        keyboardShouldPersistTaps="handled"
        automaticallyAdjustKeyboardInsets
        onScroll={onScroll}
        scrollEventThrottle={32}
      >
        <View style={[styles.inner, wide && { paddingHorizontal: gutter, paddingTop: 24 }]}>
          <Gallery tour={tour} rounded={wide} />
          <View style={[styles.back, wide ? { top: 40, left: gutter + 16 } : { top: insets.top + 12, left: 16 }]}>
            {back}
          </View>
        </View>

        <View style={[styles.inner, styles.columns, { paddingHorizontal: gutter }]}>
          <Animated.View entering={FadeIn.duration(250)} style={styles.main}>
            <View style={{ gap: 12 }}>
              <T variant="title">{tour.name}</T>
              <View style={styles.facts}>
                {reviews?.totalReviews > 0 && (
                  <View style={styles.fact}>
                    <Stars value={1} count={1} size={17} />
                    <T variant="small">
                      {formatDecimal(reviews.averageRating, 1)} ({reviews.totalReviews})
                    </T>
                  </View>
                )}
                <Fact icon="clock" text={formatMinutes(tour.durationMinutes)} />
                {tour.stops?.length > 1 && <Fact icon="map-pin" text={plural(tour.stops.length, 'parada')} />}
                <Fact icon="users" text={tr('Hasta {people}', { people: plural(tour.capacity, 'persona') })} />
              </View>
            </View>

            {tour.authorUsername && (
              <Link href={{ pathname: '/', params: { guia: tour.authorUsername } }} asChild>
                <Pressable style={styles.author} accessibilityLabel={tr('Ver todos los tours de {name}', { name: tour.authorUsername })}>
                  <Avatar name={tour.authorUsername} photo={tour.authorPhoto} />
                  <View style={{ flex: 1, minWidth: 0 }}>
                    <T variant="strong" numberOfLines={1}>@{tour.authorUsername}</T>
                    <T variant="small" color="soft">
                      {tour.authorRole === 'COMPANY' ? tr('Empresa') : tr('Viajero')} · {tr('Ver sus tours')}
                    </T>
                  </View>
                  <Icon name="chevron-right" color={colors.soft} />
                </Pressable>
              </Link>
            )}

            <View style={{ gap: 14 }}>
              <T style={{ maxWidth: 680 }}>{tour.description}</T>
              {tour.categories?.length > 0 && (
                <T variant="small" color="soft">{tour.categories.map(categoryName).join(' · ')}</T>
              )}
            </View>

            {/* Aviso persistente para el autor cuando el tour aún no tiene salidas reservables. */}
            {isAuthor && dates?.length === 0 && (
              <View style={{ padding: 14, borderRadius: radius.md, backgroundColor: colors.mist, borderWidth: 1, borderColor: colors.control }}>
                <T variant="small">{tr('Este tour aún no tiene fechas publicadas: nadie puede reservar hasta que añadas la primera salida aquí abajo.')}</T>
              </View>
            )}
            {/* Si se viene del mapa, las paradas aún no han llegado. */}
            {tour.stops && <RouteSection tour={tour} />}
            {datesFailed && !dates ? (
              <LoadError onRetry={retryDates} />
            ) : (
              <Dates
                tour={tour}
                dates={dates}
                isAuthor={isAuthor}
                selectedId={departureId}
                onSelect={(chosen) => {
                  setDepartureId(chosen);
                  setBooking(true); // en el móvil abre el panel; en pantallas anchas ya está a la vista
                }}
                onChange={setDates}
              />
            )}
            {reviewsFailed && !reviews ? (
              <LoadError onRetry={retryReviews} />
            ) : (
              <Reviews
                tourId={tour.id}
                summary={reviews}
                canWrite={!!user && !isAuthor}
                onChange={setReviews}
              />
            )}
          </Animated.View>

          {wide && (
            <View style={styles.side}>
              <BookingPanel {...panel} isAuthor={isAuthor} />
            </View>
          )}
        </View>
      </ScrollView>

      {!wide && <StatusScrim past={past} />}
      {!wide && (
        <View style={[styles.bar, { paddingBottom: insets.bottom + 12 }]}>
          <View style={{ flex: 1 }}>
            <T variant="heading">{formatPrice(tour.price)}</T>
            {Number(tour.price) > 0 && <T variant="small" color="soft">{tr('por persona')}</T>}
          </View>
          {isAuthor ? (
            <T variant="small" color="soft">{tr('Es tu tour')}</T>
          ) : (
            <Button title={tr('Reservar')} onPress={() => setBooking(true)} />
          )}
        </View>
      )}

      {/* En pantalla ancha el panel de reserva va fijo en la columna lateral; en móvil se reduce a
          una barra inferior que abre un Modal desplegable con las mismas fechas y plazas. */}
      <Modal
        visible={booking && !wide}
        transparent
        animationType="slide"
        accessibilityViewIsModal
        onRequestClose={() => setBooking(false)}
      >
        <Pressable style={{ flex: 1, backgroundColor: 'rgba(0,0,0,0.45)' }} onPress={() => setBooking(false)} accessibilityLabel={tr('Cerrar')} />
        <View role="dialog" aria-modal="true" aria-label={tr('Reservar tour')} style={[styles.sheet, { paddingBottom: insets.bottom + 8 }]}>
          <View style={{ alignItems: 'flex-end' }}>
            <IconButton name="x" label={tr('Cerrar')} size={40} onPress={() => setBooking(false)} />
          </View>
          <ScrollView>
            <BookingPanel {...panel} flat onLeave={() => setBooking(false)} />
          </ScrollView>
        </View>
      </Modal>
    </View>
  );
}

function Fact({ icon, text }) {
  return (
    <View style={styles.fact}>
      <Icon name={icon} size={17} color={colors.primary} />
      <T variant="small">{text}</T>
    </View>
  );
}

function Loading({ gutter }) {
  return (
    <View style={[styles.inner, { padding: gutter, gap: 20 }]} accessibilityLabel={tr('Cargando el tour')}>
      <Skeleton style={{ height: 320, borderRadius: radius.lg }} />
      <Skeleton style={{ height: 36, width: '60%' }} />
      <Skeleton style={{ height: 18, width: '35%' }} />
      <Skeleton style={{ height: 90 }} />
    </View>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.page },
  inner: { width: '100%', maxWidth: MAX_WIDTH + 64, alignSelf: 'center' },
  back: { position: 'absolute' },
  floating: { borderRadius: radius.full, ...shadow },
  columns: { flexDirection: 'row', alignItems: 'flex-start', gap: 56, paddingTop: 28, paddingBottom: 72 },
  main: { flex: 1, minWidth: 0, gap: 36 },
  side: { width: 360, position: process.env.EXPO_OS === 'web' ? 'sticky' : 'relative', top: 24 },
  facts: { flexDirection: 'row', flexWrap: 'wrap', columnGap: 20, rowGap: 8 },
  fact: { flexDirection: 'row', alignItems: 'center', gap: 7 },
  author: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 14,
    paddingVertical: 16,
    borderTopWidth: 1,
    borderBottomWidth: 1,
    borderColor: colors.line,
  },
  bar: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 20,
    paddingTop: 12,
    backgroundColor: colors.surface,
    borderTopWidth: 1,
    borderTopColor: colors.line,
  },
  sheet: {
    maxHeight: '85%',
    paddingHorizontal: 20,
    paddingTop: 12,
    backgroundColor: colors.surface,
    borderTopLeftRadius: radius.lg,
    borderTopRightRadius: radius.lg,
    boxShadow: '0 -8px 40px rgba(0, 0, 0, 0.2)',
  },
});
