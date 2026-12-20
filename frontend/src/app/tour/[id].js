import { Link, router, useLocalSearchParams } from 'expo-router';
import { useEffect, useState } from 'react';
import { Modal, Pressable, ScrollView, StyleSheet, View } from 'react-native';
import Animated, { FadeIn } from 'react-native-reanimated';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { getOccurrences, getReviews, getTour } from '../../api';
import { TopBar } from '../../components/NavBar';
import { Skeleton } from '../../components/Skeleton';
import StatusScrim, { usePast } from '../../components/StatusScrim';
import { Button, Empty, Icon, IconButton, LoadError, T } from '../../components/ui';
import { capitalize, formatMinutes, formatPrice, plural } from '../../format';
import { useSession } from '../../session';
import { colors, MAX_WIDTH, radius, shadow, useLayout } from '../../theme';
import { useToast } from '../../toast';
import BookingPanel from '../../tour/BookingPanel';
import Dates from '../../tour/Dates';
import Gallery from '../../tour/Gallery';
import Reviews, { Stars } from '../../tour/Reviews';
import RouteSection from '../../tour/RouteSection';
import { recallTour, rememberTours } from '../../tourCache';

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
          title="Dirección de tour no válida"
          text="El enlace que has abierto no corresponde a un tour válido."
          action={<Button title="Explorar tours" onPress={() => router.replace('/')} />}
        />
      </View>
    );
  }
  return <TourPage key={id} id={id} />;
}

const goBack = () => (router.canGoBack() ? router.back() : router.replace('/'));

/**
 * La ficha de un tour. Se abre al momento con lo que ya sabía la tarjeta y, mientras, pide al backend
 * los datos completos, las fechas y las reseñas.
 */
function TourPage({ id }) {
  const { wide, gutter } = useLayout();
  const insets = useSafeAreaInsets();
  const { user } = useSession();
  const toast = useToast();
  const [tour, setTour] = useState(() => recallTour(id));
  const [dates, setDates] = useState(null);
  const [reviews, setReviews] = useState(null);
  const [failure, setFailure] = useState(null);
  const [incomplete, setIncomplete] = useState(false); // faltan las fechas o las opiniones
  const [attempt, setAttempt] = useState(0);
  const { past, onScroll } = usePast(260); // lo que miden las fotos en el móvil, menos la franja
  const [departureId, setDepartureId] = useState(null); // salida elegida para reservar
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
    // Si fallan las fechas o las reseñas, el resto de la ficha sigue sirviendo.
    const ifFailed = ifCurrent((err) => {
      setIncomplete(true);
      toast(err);
    });
    getOccurrences(id).then(ifCurrent(setDates), ifFailed);
    getReviews(id).then(ifCurrent(setReviews), ifFailed);
    return () => {
      current = false;
    };
  }, [id, attempt, toast]);

  if (!tour) {
    return (
      <View style={styles.screen}>
        {wide && <TopBar />}
        {failure ? (
          <View style={{ paddingTop: insets.top + 40 }}>
            <Empty
              icon="map-pin"
              title={failure.status === 404 ? 'Este tour ya no existe' : 'No hemos podido abrir el tour'}
              text={failure.status === 404 ? 'Puede que su autor lo haya retirado.' : failure.message}
              action={
                failure.status === 404 ? (
                  <Button title="Explorar tours" onPress={() => router.replace('/')} />
                ) : (
                  <Button
                    title="Reintentar"
                    onPress={() => {
                      setFailure(null);
                      setAttempt(attempt + 1);
                    }}
                  />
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

  const isAuthor = user?.id === tour.authorId;
  const panel = {
    tour,
    dates,
    selectedId: departureId,
    onSelect: setDepartureId,
    // Tras reservar, las plazas libres han cambiado. Si falla, se queda lo que había.
    onChanged: () => getOccurrences(id).then(setDates, () => {}),
  };
  const back = (
    <IconButton name="arrow-left" label="Volver" back={colors.white} onPress={goBack} style={styles.floating} />
  );

  return (
    <View style={styles.screen}>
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
                      {reviews.averageRating.toFixed(1).replace('.', ',')} ({reviews.totalReviews})
                    </T>
                  </View>
                )}
                <Fact icon="clock" text={formatMinutes(tour.durationMinutes)} />
                {tour.stops?.length > 1 && <Fact icon="map-pin" text={plural(tour.stops.length, 'parada')} />}
                <Fact icon="users" text={`Hasta ${plural(tour.capacity, 'persona')}`} />
              </View>
            </View>

            {tour.authorUsername && (
              <Link href={{ pathname: '/', params: { guia: tour.authorUsername } }} asChild>
                <Pressable style={styles.author} accessibilityLabel={`Ver todos los tours de ${tour.authorUsername}`}>
                  <View style={styles.avatar}>
                    <T variant="strong" color="white">{tour.authorUsername.charAt(0).toUpperCase()}</T>
                  </View>
                  <View style={{ flex: 1, minWidth: 0 }}>
                    <T variant="strong" numberOfLines={1}>@{tour.authorUsername}</T>
                    <T variant="small" color="soft">
                      {tour.authorRole === 'COMPANY' ? 'Empresa' : 'Viajero'} · Ver sus tours
                    </T>
                  </View>
                  <Icon name="chevron-right" color={colors.soft} />
                </Pressable>
              </Link>
            )}

            <View style={{ gap: 14 }}>
              <T style={{ maxWidth: 680 }}>{tour.description}</T>
              {tour.categories?.length > 0 && (
                <T variant="small" color="soft">{tour.categories.map(capitalize).join(' · ')}</T>
              )}
            </View>

            <RouteSection tour={tour} />
            {incomplete && (!dates || !reviews) ? (
              <LoadError
                onRetry={() => {
                  setIncomplete(false);
                  setAttempt(attempt + 1);
                }}
              />
            ) : (
              <>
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
                <Reviews
                  tourId={tour.id}
                  summary={reviews}
                  canWrite={!!user && !isAuthor}
                  onChange={setReviews}
                />
              </>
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
            {Number(tour.price) > 0 && <T variant="small" color="soft">por persona</T>}
          </View>
          {isAuthor ? (
            <T variant="small" color="soft">Es tu tour</T>
          ) : (
            <Button title="Reservar" onPress={() => setBooking(true)} />
          )}
        </View>
      )}

      <Modal visible={booking && !wide} transparent animationType="slide" onRequestClose={() => setBooking(false)}>
        <Pressable style={{ flex: 1 }} onPress={() => setBooking(false)} accessibilityLabel="Cerrar" />
        <View style={[styles.sheet, { paddingBottom: insets.bottom + 8 }]}>
          <View style={{ alignItems: 'flex-end' }}>
            <IconButton name="x" label="Cerrar" size={40} onPress={() => setBooking(false)} />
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
    <View style={[styles.inner, { padding: gutter, gap: 20 }]} accessibilityLabel="Cargando el tour">
      <Skeleton style={{ height: 320, borderRadius: radius.lg }} />
      <Skeleton style={{ height: 36, width: '60%' }} />
      <Skeleton style={{ height: 18, width: '35%' }} />
      <Skeleton style={{ height: 90 }} />
    </View>
  );
}

const styles = StyleSheet.create({
  screen: { flex: 1, backgroundColor: colors.white },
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
  avatar: {
    width: 46,
    height: 46,
    borderRadius: 23,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: colors.primary,
  },
  bar: {
    flexDirection: 'row',
    alignItems: 'center',
    paddingHorizontal: 20,
    paddingTop: 12,
    backgroundColor: colors.white,
    borderTopWidth: 1,
    borderTopColor: colors.line,
  },
  sheet: {
    maxHeight: '85%',
    paddingHorizontal: 20,
    paddingTop: 12,
    backgroundColor: colors.white,
    borderTopLeftRadius: radius.lg,
    borderTopRightRadius: radius.lg,
    boxShadow: '0 -8px 40px rgba(0, 0, 0, 0.2)',
  },
});
