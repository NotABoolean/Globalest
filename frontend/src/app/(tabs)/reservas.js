import { router, useFocusEffect } from 'expo-router';
import { useCallback, useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import Animated, { FadeInDown } from 'react-native-reanimated';
import { cancelBooking, getMyBookings, getTourQuietly } from '../../api';
import Page from '../../components/Page';
import { Skeleton } from '../../components/Skeleton';
import { openTour, TourCover } from '../../components/TourCard';
import { Button, Empty, LoadError, T } from '../../components/ui';
import { formatPrice, plural } from '../../format';
import { useSession } from '../../session';
import { colors, radius } from '../../theme';
import { useToast } from '../../toast';
import { dayText, hoursText } from '../../tour/departures';
import { recallTour, rememberTours } from '../../tourCache';

/** Mis reservas: primero lo que viene, después lo ya hecho y al final lo cancelado. */
export default function Bookings() {
  const { user, ready } = useSession();
  const toast = useToast();
  const [bookings, setBookings] = useState(null);
  const [failed, setFailed] = useState(false);
  const [now, setNow] = useState(0); // la hora a la que se cargó la lista: decide qué ha pasado ya
  const [, setNames] = useState(0);

  const load = useCallback(async () => {
    try {
      const list = await getMyBookings();
      setBookings(list);
      setNow(Date.now());
      setFailed(false);
      // Una reserva solo trae el id del tour: se piden los datos de los que aún no conocemos.
      const unknown = [...new Set(list.map((b) => b.tourId))].filter((id) => !recallTour(id));
      const found = await Promise.allSettled(unknown.map(getTourQuietly));
      rememberTours(found.filter((r) => r.status === 'fulfilled').map((r) => r.value));
      setNames((n) => n + 1); // vuelve a pintar la lista, ahora con los nombres
    } catch (err) {
      setFailed(true);
      toast(err);
    }
  }, [toast]);

  // Se recarga cada vez que entras: quizá acabas de reservar algo.
  useFocusEffect(
    useCallback(() => {
      if (user) load();
      else setBookings(null);
    }, [user, load])
  );

  if (ready && !user) {
    return (
      <Page width={760}>
        <Empty
          icon="bookmark"
          title="Tus reservas, en un solo sitio"
          text="Entra en tu cuenta para verlas o cancelarlas."
          action={<Button title="Entrar" onPress={() => router.navigate('/cuenta')} />}
        />
      </Page>
    );
  }

  const startOf = (b) => Date.parse(b.departure.startsAt);
  const confirmed = bookings?.filter((b) => b.status === 'CONFIRMED') ?? [];
  const groups = [
    { title: 'Próximas', list: confirmed.filter((b) => startOf(b) > now).sort((a, b) => startOf(a) - startOf(b)) },
    { title: 'Ya hechas', list: confirmed.filter((b) => startOf(b) <= now).sort((a, b) => startOf(b) - startOf(a)) },
    { title: 'Canceladas', list: bookings?.filter((b) => b.status !== 'CONFIRMED') ?? [] },
  ];

  return (
    <Page width={760}>
      <T variant="title">Mis reservas</T>
      {!bookings && failed && <LoadError onRetry={load} />}
      {!bookings && !failed && [1, 2].map((n) => <Skeleton key={n} style={{ height: 128, borderRadius: radius.lg }} />)}
      {bookings?.length === 0 && (
        <Empty
          icon="bookmark"
          title="Todavía no has reservado nada"
          text="Cuando reserves un tour, aparecerá aquí."
          action={<Button title="Explorar tours" onPress={() => router.navigate('/')} />}
        />
      )}
      {groups.filter(({ list }) => list.length > 0).map(({ title, list }) => (
        <View key={title} style={{ gap: 14 }}>
          <T variant="heading">{title}</T>
          {list.map((b, i) => <Booking key={b.id} booking={b} now={now} index={i} onChange={load} />)}
        </View>
      ))}
    </Page>
  );
}

/** Una reserva. Cancelar pide confirmación en el mismo sitio, para no hacerlo por error. */
function Booking({ booking, now, index, onChange }) {
  const toast = useToast();
  const [asking, setAsking] = useState(false);
  const [sending, setSending] = useState(false);
  const tour = recallTour(booking.tourId);
  const { departure } = booking; // null en las reservas de cuando no se elegía fecha
  const off = booking.status !== 'CONFIRMED';
  const started = departure && Date.parse(departure.startsAt) <= now;
  const cancellable = !off && now <= Date.parse(booking.cancellableUntil);

  async function cancel() {
    setSending(true);
    try {
      await cancelBooking(booking.id);
      toast('Reserva cancelada.');
      await onChange();
    } catch (err) {
      toast(err);
    } finally {
      setSending(false);
      setAsking(false);
    }
  }

  return (
    <Animated.View entering={FadeInDown.duration(280).delay(Math.min(index, 6) * 50)} style={[styles.booking, off && { opacity: 0.6 }]}>
      <Pressable role="link" onPress={() => openTour(booking.tourId)} accessibilityLabel={`Abrir ${tour?.name ?? 'el tour'}`}>
        <TourCover tour={tour ?? {}} style={styles.cover} />
      </Pressable>
      <View style={styles.info}>
        <T variant="strong" numberOfLines={2}>{tour?.name ?? 'Tour reservado'}</T>
        <T variant="small">
          {departure ? `${dayText(departure)}, ${hoursText(departure)}` : 'Sin fecha'}
        </T>
        <T variant="small" color="soft">
          {plural(booking.seats, 'plaza')} · {formatPrice(booking.totalPrice)}
        </T>
        {!off && !started && !cancellable && (
          <T variant="small" color="routeDark">Faltan menos de 24 horas: ya no se puede cancelar.</T>
        )}
        {cancellable && (
          <View style={styles.actions}>
            {asking ? (
              <>
                <Button small kind="danger" title="Sí, cancelar" loading={sending} onPress={cancel} />
                <Button small kind="quiet" title="Mantener" disabled={sending} onPress={() => setAsking(false)} />
              </>
            ) : (
              <Button small kind="quiet" title="Cancelar reserva" onPress={() => setAsking(true)} />
            )}
          </View>
        )}
      </View>
    </Animated.View>
  );
}

const styles = StyleSheet.create({
  booking: {
    flexDirection: 'row',
    gap: 16,
    padding: 12,
    borderRadius: radius.lg,
    borderWidth: 1,
    borderColor: colors.line,
  },
  cover: { width: 112, height: 112, borderRadius: radius.md },
  info: { flex: 1, minWidth: 0, gap: 2, justifyContent: 'center' },
  actions: { flexDirection: 'row', flexWrap: 'wrap', gap: 8, marginTop: 8 },
});
