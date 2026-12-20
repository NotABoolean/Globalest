import { router } from 'expo-router';
import { useRef, useState } from 'react';
import { StyleSheet, View } from 'react-native';
import Animated, { FadeIn } from 'react-native-reanimated';
import { createBooking, newIdempotencyKey } from '../api';
import { Button, Icon, Stepper, T } from '../components/ui';
import { formatPrice, plural } from '../format';
import { useSession } from '../session';
import { colors, radius, shadow } from '../theme';
import { useToast } from '../toast';

/**
 * Elegir plazas, ver el total y reservar. "flat" quita el marco, para usarlo dentro del panel del
 * móvil, y "onLeave" avisa de que se va a otra pantalla.
 */
export default function BookingPanel({ tour, isAuthor, flat, onLeave }) {
  const { user } = useSession();
  const toast = useToast();
  const [seats, setSeats] = useState(1);
  const [sending, setSending] = useState(false);
  const [booked, setBooked] = useState(null);
  // La clave identifica este intento. Si la conexión se corta y vuelves a pulsar, se envía la misma y
  // el backend sabe que no es otra reserva. Solo se cambia al variar las plazas o al terminar.
  const key = useRef(null);

  function changeSeats(next) {
    key.current = null;
    setSeats(next);
  }

  function go(href) {
    onLeave?.();
    router.push(href);
  }

  async function book() {
    if (!user) {
      go({ pathname: '/cuenta', params: { volver: tour.id } });
      return;
    }
    setSending(true);
    key.current ??= newIdempotencyKey();
    try {
      setBooked(await createBooking({ tourId: tour.id, seats }, key.current));
      key.current = null;
    } catch (err) {
      if (err.code !== 'NETWORK') key.current = null;
      toast(err);
    } finally {
      setSending(false);
    }
  }

  const frame = [styles.panel, !flat && styles.framed];

  if (booked) {
    return (
      <Animated.View entering={FadeIn.duration(250)} style={[frame, { alignItems: 'center' }]} accessibilityLiveRegion="polite">
        <View style={styles.check}><Icon name="check" size={30} color={colors.ok} /></View>
        <T variant="heading">Reserva confirmada</T>
        <T color="soft" style={{ textAlign: 'center' }}>
          {plural(booked.seats, 'plaza')} · {formatPrice(booked.totalPrice)}
        </T>
        <Button title="Ver mis reservas" onPress={() => go('/reservas')} style={{ alignSelf: 'stretch' }} />
      </Animated.View>
    );
  }

  return (
    <View style={frame}>
      <View style={{ flexDirection: 'row', alignItems: 'baseline', gap: 6 }}>
        <T variant="title">{formatPrice(tour.price)}</T>
        {Number(tour.price) > 0 && <T variant="small" color="soft">por persona</T>}
      </View>

      {isAuthor ? (
        <T color="soft">Es tu tour: puedes añadirle fechas más abajo.</T>
      ) : (
        <>
          <Stepper
            label="Personas"
            hint={`Grupos de hasta ${tour.capacity}`}
            value={seats}
            max={tour.capacity}
            onChange={changeSeats}
          />
          <View style={styles.total}>
            <T variant="strong">Total</T>
            <T variant="heading">{formatPrice(tour.price * seats)}</T>
          </View>
          <Button title={user ? 'Reservar' : 'Entrar y reservar'} loading={sending} onPress={book} />
          <T variant="small" color="soft" style={{ textAlign: 'center' }}>
            Reservas plazas en el tour. De momento no se elige fecha.
          </T>
        </>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  panel: { gap: 18, paddingBottom: 12 },
  framed: { padding: 24, borderRadius: radius.lg, borderWidth: 1, borderColor: colors.line, ...shadow },
  total: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    alignItems: 'center',
    paddingTop: 16,
    borderTopWidth: 1,
    borderTopColor: colors.line,
  },
  check: {
    width: 64,
    height: 64,
    borderRadius: 32,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: colors.okTint,
  },
});
