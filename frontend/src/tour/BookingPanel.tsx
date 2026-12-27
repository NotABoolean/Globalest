import { router, type Href } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import Animated, { FadeIn } from 'react-native-reanimated';
import { createBooking, type Booking, type Tour, type TourOccurrence } from '../api';
import { Skeleton } from '../components/Skeleton';
import { Button, Icon, Stepper, T, Touch } from '../components/ui';
import { formatPrice, plural } from '../format';
import { tr } from '../i18n';
import { useSession } from '../session';
import { colors, radius, shadow } from '../theme';
import { useToast } from '../toast';
import { createBookingAttempt } from './bookingAttempt';
import { canStillCancel, dayText, hoursText, isOtherZone, upcoming } from './departures';

const SHOWN = 4; // salidas a la vista antes de pulsar "Ver todas"

/**
 * Elegir salida y plazas, ver el total y reservar. "selectedId" es la salida elegida; la guarda la
 * ficha, porque también se puede elegir en "Próximas fechas".
 *
 * "flat" quita el marco, para usarlo dentro del panel del móvil. "onLeave" avisa de que se va a otra
 * pantalla y "onChanged" de que las plazas libres pueden haber cambiado.
 */
export default function BookingPanel({
  tour,
  dates,
  selectedId,
  initialSeats = 1,
  onSelect,
  isAuthor,
  flat,
  onLeave,
  onChanged,
}: {
  tour: Pick<Tour, 'id' | 'price' | 'capacity'>;
  dates: readonly TourOccurrence[] | null | undefined;
  selectedId?: string | null;
  initialSeats?: number;
  onSelect: (id: string) => void;
  isAuthor?: boolean;
  flat?: boolean;
  onLeave?: () => void;
  onChanged?: () => void;
}) {
  const { user } = useSession();
  const toast = useToast();
  const [wanted, setWanted] = useState(initialSeats);
  const [sending, setSending] = useState(false);
  const [booked, setBooked] = useState<Booking | null>(null);
  const [showAll, setShowAll] = useState(false);
  const [attempt] = useState(createBookingAttempt);

  const departures = dates && upcoming(dates);
  const selected = departures?.find((d) => d.id === selectedId && d.availableSeats > 0);
  // Si cambias a una salida con menos plazas libres, se ajusta a las que quedan.
  const seats = Math.min(wanted, selected?.availableSeats ?? wanted);

  function go(href: Href) {
    onLeave?.();
    router.push(href);
  }

  async function book() {
    if (!user) {
      go({
        pathname: '/cuenta',
        params: {
          volver: tour.id,
          ...(selected?.id ? { salida: selected.id } : {}),
          plazas: String(seats),
        },
      });
      return;
    }
    if (!selected) return;
    setSending(true);
    const request = { occurrenceId: selected.id, seats };
    try {
      setBooked(await createBooking(request, attempt.keyFor(request)));
      attempt.finish();
    } catch (err) {
      // Sin conexión no se sabe si la reserva llegó: se conserva el intento para repetirlo.
      const isNetwork = Boolean(err && typeof err === 'object' && 'code' in err && err.code === 'NETWORK');
      if (!isNetwork) attempt.finish();
      toast(err);
    } finally {
      setSending(false);
      onChanged?.();
    }
  }

  const frame = [styles.panel, !flat && styles.framed];

  if (booked) {
    return (
      <Animated.View entering={FadeIn.duration(250)} style={[frame, { alignItems: 'center' }]} accessibilityLiveRegion="polite">
        <View style={styles.check}><Icon name="check" size={30} color={colors.ok} /></View>
        <T variant="heading">{tr('Reserva confirmada')}</T>
        {booked.departure && (
          <T style={{ textAlign: 'center' }}>
            {dayText(booked.departure)}, {hoursText(booked.departure)}
          </T>
        )}
        <T color="soft" style={{ textAlign: 'center' }}>
          {plural(booked.seats, 'plaza')} · {formatPrice(booked.totalPrice)}
        </T>
        <Button title={tr('Ver mis reservas')} onPress={() => go('/reservas')} style={{ alignSelf: 'stretch' }} />
      </Animated.View>
    );
  }

  return (
    <View style={frame}>
      <View style={{ flexDirection: 'row', alignItems: 'baseline', gap: 6 }}>
        <T variant="title">{formatPrice(tour.price)}</T>
        {Number(tour.price) > 0 && <T variant="small" color="soft">{tr('por persona')}</T>}
      </View>

      {isAuthor && <T color="soft">{tr('Es tu tour: puedes añadirle fechas más abajo.')}</T>}
      {!isAuthor && !departures && <Skeleton style={{ height: 120 }} />}
      {!isAuthor && departures && departures.length === 0 && (
        <T color="soft">{tr('Todavía no se puede reservar: su autor no ha publicado próximas fechas.')}</T>
      )}

      {!isAuthor && departures && departures.length > 0 && (
        <>
          <View style={{ gap: 8 }} role="radiogroup" aria-label={tr('Elige una fecha')}>
            <T variant="strong">{tr('Elige una fecha')}</T>
            {(showAll ? departures : departures.slice(0, SHOWN)).map((d) => (
              <DepartureRow key={d.id} departure={d} selected={d.id === selected?.id} onPress={() => onSelect(d.id)} />
            ))}
            {!showAll && departures.length > SHOWN && (
              <Button small kind="quiet" title={tr('Ver las {n} fechas', { n: departures.length })} onPress={() => setShowAll(true)} />
            )}
            {isOtherZone(departures[0]) && (
              <T variant="small" color="soft">{tr('Las horas son las del lugar del tour.')}</T>
            )}
          </View>

          <Stepper label={tr('Personas')} value={seats} max={selected?.availableSeats ?? tour.capacity} onChange={setWanted} />
          <View style={styles.total}>
            <T variant="strong">{tr('Total')}</T>
            <T variant="heading">{formatPrice(tour.price * seats)}</T>
          </View>
          <Button title={user ? tr('Reservar') : tr('Entrar y reservar')} disabled={!selected} loading={sending} onPress={book} />
          {selected && (
            <T variant="small" color={canStillCancel(selected) ? 'soft' : 'routeText'} style={{ textAlign: 'center' }}>
              {canStillCancel(selected)
                ? tr('Puedes cancelar hasta 24 horas antes.')
                : tr('Sale en menos de 24 horas: no podrás cancelar.')}
            </T>
          )}
        </>
      )}
    </View>
  );
}

/** Una salida que se puede elegir: día, horas y plazas libres. */
function DepartureRow({
  departure,
  selected,
  onPress,
}: {
  departure: TourOccurrence;
  selected: boolean;
  onPress: () => void;
}) {
  const full = departure.availableSeats === 0;
  return (
    <Touch
      role="radio"
      aria-checked={selected}
      disabled={full}
      onPress={onPress}
      accessibilityLabel={`${dayText(departure)}, ${hoursText(departure)}, ${full ? tr('Completa') : tr('quedan {n}', { n: departure.availableSeats })}`}
      style={({ hovered }) => [
        styles.row,
        hovered && !full && { borderColor: colors.primary },
        selected && { borderColor: colors.primary, backgroundColor: colors.tint },
        full && { opacity: 0.5 },
      ]}
    >
      <View style={{ flex: 1 }}>
        <T variant="strong">{dayText(departure)}</T>
        <T variant="small" color="soft">{hoursText(departure)}</T>
      </View>
      <T variant="small" color="soft">{full ? tr('Completa') : plural(departure.availableSeats, 'libre')}</T>
    </Touch>
  );
}

const styles = StyleSheet.create({
  panel: { gap: 18, paddingBottom: 12 },
  framed: { padding: 24, borderRadius: radius.lg, borderWidth: 1, borderColor: colors.line, ...shadow },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    paddingHorizontal: 14,
    paddingVertical: 8,
    borderRadius: radius.md,
    borderWidth: 1,
    borderColor: colors.line,
    backgroundColor: colors.surface,
  },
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
