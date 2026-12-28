import { useMemo, useState } from 'react';
import { ScrollView, StyleSheet, View } from 'react-native';
import Animated, { FadeInDown } from 'react-native-reanimated';
import { addOccurrence, getOccurrences, type Tour, type TourOccurrence } from '../api';
import { Skeleton } from '../components/Skeleton';
import { Button, Stepper, T, Touch } from '../components/ui';
import { dateParts, plural, toClock, toIsoDate } from '../format';
import { tr } from '../i18n';
import { colors, radius, type ColorName } from '../theme';
import { useToast } from '../toast';
import CancelDate from './CancelDate';
import { dayText, hoursText, upcoming } from './departures';

const DAY = 24 * 60; // minutos que tiene un día
const DAYS_AHEAD = 60;

type DatesTour = Pick<Tour, 'id' | 'durationMinutes' | 'capacity'>;

/**
 * Las próximas fechas del tour. Al pulsar una, queda elegida para reservar (onSelect). Su autor no
 * reserva: puede añadir más y, al pulsar una, cancelarla.
 */
export default function Dates({
  tour,
  dates,
  isAuthor,
  selectedId,
  onSelect,
  onChange,
}: {
  tour: DatesTour;
  dates: readonly TourOccurrence[] | null | undefined;
  isAuthor?: boolean;
  selectedId?: string | null;
  onSelect: (id: string) => void;
  onChange: (dates: TourOccurrence[]) => void;
}) {
  const [adding, setAdding] = useState(false);
  const [cancellingId, setCancellingId] = useState<string | null>(null);
  const next = dates && upcoming(dates);
  const cancelling = isAuthor ? next?.find((d) => d.id === cancellingId) : undefined;

  return (
    <View style={{ gap: 18 }}>
      <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', gap: 12 }}>
        <T variant="heading">{tr('Próximas fechas')}</T>
        {isAuthor && !adding && <Button small kind="quiet" icon="plus" title={tr('Añadir')} onPress={() => setAdding(true)} />}
      </View>

      {adding && (
        <NewDate
          tour={tour}
          onClose={() => setAdding(false)}
          onAdded={(list) => {
            onChange(list);
            setAdding(false);
          }}
        />
      )}

      {!next && <Skeleton style={{ height: 96 }} />}
      {next && next.length === 0 && (
        <T color="soft">
          {isAuthor
            ? tr('Todavía no hay fechas. Añade la primera para que se sepa cuándo sales.')
            : tr('Su autor aún no ha publicado fechas.')}
        </T>
      )}
      {next && next.length > 0 && (
        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: 12 }}>
          {next.map((d) => {
            const date = `${dayText(d)}, ${hoursText(d)}`;
            const selected = d.id === (isAuthor ? cancellingId : selectedId);
            return (
              <Touch
                key={d.id}
                disabled={!isAuthor && d.availableSeats === 0}
                aria-pressed={selected}
                accessibilityLabel={isAuthor ? tr('Cancelar la salida del {date}', { date }) : tr('Elegir {date}', { date })}
                onPress={() => (isAuthor ? setCancellingId(selected ? null : d.id) : onSelect(d.id))}
                style={[styles.date, selected && styles.dateSelected]}
              >
                <DayLabel iso={d.date} />
                <T variant="small">{hoursText(d)}</T>
                <T variant="small" color="soft">{seatsText(d, isAuthor)}</T>
              </Touch>
            );
          })}
        </ScrollView>
      )}
      {isAuthor && next && next.length > 0 && !cancelling && (
        <T variant="small" color="soft">{tr('Pulsa una fecha si necesitas cancelarla.')}</T>
      )}
      {cancelling && (
        <CancelDate
          key={cancelling.id}
          tourId={tour.id}
          date={cancelling}
          onCancelled={() => {
            onChange((dates ?? []).filter((d) => d.id !== cancelling.id));
            setCancellingId(null);
          }}
          onStale={() => getOccurrences(tour.id).then(onChange, () => {})}
          onClose={() => setCancellingId(null)}
        />
      )}
    </View>
  );
}

/** Al autor le interesa cuánto ha vendido; al viajero, cuánto queda. */
function seatsText(
  { availableSeats, capacity }: Pick<TourOccurrence, 'availableSeats' | 'capacity'>,
  isAuthor?: boolean,
): string {
  if (isAuthor) return tr('{n} de {total} reservadas', { n: capacity - availableSeats, total: capacity });
  return availableSeats === 0 ? tr('Completa') : plural(availableSeats, 'libre');
}

/** "mar / 22 / dic", como una hoja de calendario. */
function DayLabel({ iso, color = 'ink' }: { iso: string; color?: ColorName }) {
  const { weekday, day, month } = dateParts(iso);
  return (
    <View style={{ alignItems: 'center' }}>
      <T variant="small" color={color} style={{ lineHeight: 18 }}>{weekday}</T>
      <T variant="heading" color={color} style={{ lineHeight: 28 }}>{day}</T>
      <T variant="small" color={color} style={{ lineHeight: 18 }}>{month}</T>
    </View>
  );
}

/**
 * Formulario para una fecha nueva. Se elige todo con toques: así funciona igual en cualquier
 * dispositivo y no se puede escribir un día que no existe. La hora de fin sale de la duración.
 */
function NewDate({
  tour,
  onAdded,
  onClose,
}: {
  tour: DatesTour;
  onAdded: (list: TourOccurrence[]) => void;
  onClose: () => void;
}) {
  const toast = useToast();
  const days = useMemo(() => {
    const now = new Date();
    return Array.from({ length: DAYS_AHEAD }, (_, i) =>
      toIsoDate(new Date(now.getFullYear(), now.getMonth(), now.getDate() + i + 1)),
    );
  }, []);
  // El backend exige empezar y acabar el mismo día, así que un tour muy largo acaba a las 23:59.
  const latest = Math.max(0, Math.floor((DAY - 1 - tour.durationMinutes) / 30) * 30);
  const [day, setDay] = useState(days[0]);
  const [start, setStart] = useState(Math.min(600, latest));
  const [capacity, setCapacity] = useState(tour.capacity);
  const [saving, setSaving] = useState(false);
  const end = Math.min(DAY - 1, start + tour.durationMinutes);

  async function save() {
    setSaving(true);
    try {
      await addOccurrence(tour.id, {
        date: day,
        startTime: `${toClock(start)}:00`,
        endTime: `${toClock(end)}:00`,
        capacity,
      });
    } catch (err) {
      setSaving(false);
      toast(err);
      return;
    }
    toast(tr('Fecha añadida.'));
    try {
      onAdded(await getOccurrences(tour.id));
    } catch {
      // La fecha ya se guardó; si falla el refresco no mostramos error de creación ni arriesgamos duplicarla.
      setSaving(false);
      onClose();
    }
  }

  return (
    <Animated.View entering={FadeInDown.duration(220)} style={styles.form}>
      <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: 8 }}>
        {days.map((iso) => (
          <Touch
            key={iso}
            onPress={() => setDay(iso)}
            aria-pressed={iso === day}
            style={[styles.day, iso === day && { backgroundColor: colors.primary, borderColor: colors.primary }]}
          >
            <DayLabel iso={iso} color={iso === day ? 'onPrimary' : 'ink'} />
          </Touch>
        ))}
      </ScrollView>
      <Stepper
        label={tr('Empieza')}
        hint={tr('Acaba a las {time}', { time: toClock(end) })}
        value={start}
        min={0}
        max={latest}
        step={30}
        format={toClock}
        onChange={setStart}
      />
      <Stepper label={tr('Plazas')} value={capacity} max={Math.max(999, tour.capacity)} onChange={setCapacity} />
      <View style={{ flexDirection: 'row', gap: 10, justifyContent: 'flex-end' }}>
        <Button small kind="white" title={tr('Cancelar')} onPress={onClose} />
        <Button small title={tr('Añadir fecha')} loading={saving} onPress={save} />
      </View>
    </Animated.View>
  );
}

const styles = StyleSheet.create({
  date: {
    minWidth: 112,
    alignItems: 'center',
    gap: 2,
    paddingVertical: 12,
    paddingHorizontal: 16,
    borderRadius: radius.md,
    borderWidth: 1,
    borderColor: colors.line,
  },
  dateSelected: { borderColor: colors.primary, backgroundColor: colors.tint },
  form: { gap: 18, padding: 18, borderRadius: radius.lg, borderWidth: 1, borderColor: colors.line },
  day: {
    width: 62,
    paddingVertical: 8,
    borderRadius: radius.md,
    borderWidth: 1,
    borderColor: colors.line,
    backgroundColor: colors.surface,
  },
});
