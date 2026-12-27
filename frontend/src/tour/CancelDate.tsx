import { useState } from 'react';
import { StyleSheet, View } from 'react-native';
import Animated, { FadeInDown } from 'react-native-reanimated';
import { cancelOccurrence, type TourOccurrence } from '../api';
import { Button, T } from '../components/ui';
import { tr } from '../i18n';
import { colors, radius } from '../theme';
import { useToast } from '../toast';
import { dayText, hoursText, needsForceMajeure } from './departures';
import ForceMajeureForm, { NO_REASON, toForceMajeure } from './ForceMajeureForm';

/**
 * Cancelar una fecha; solo lo ve quien organiza el tour. Con menos de 7 días y gente apuntada pide el motivo. El
 * servidor vuelve a comprobarlo: si alguien reserva con esto abierto, lo pide entonces, sin perder lo escrito, y
 * "onStale" avisa de que hay que volver a pedir las fechas para enseñar las plazas de ahora.
 */
export default function CancelDate({
  tourId,
  date,
  onCancelled,
  onStale,
  onClose,
}: {
  tourId: string;
  date: TourOccurrence;
  onCancelled: () => void;
  onStale: () => void;
  onClose: () => void;
}) {
  const toast = useToast();
  const [draft, setDraft] = useState(NO_REASON);
  const [refused, setRefused] = useState(false);
  const [sending, setSending] = useState(false);
  const booked = date.capacity - date.availableSeats;
  const needsReason = refused || needsForceMajeure(date);
  const forceMajeure = needsReason ? toForceMajeure(draft) : null;

  async function cancel() {
    setSending(true);
    try {
      await cancelOccurrence(tourId, date.id, forceMajeure ?? undefined);
    } catch (err) {
      const code = err instanceof Error && 'code' in err ? err.code : null;
      toast(err);
      setSending(false);
      if (code === 'FORCE_MAJEURE_REQUIRED') {
        setRefused(true);
        onStale();
      }
      if (code === 'OCCURRENCE_NOT_FOUND') onCancelled(); // ya estaba cancelada, quizá porque se perdió la respuesta
      return;
    }
    toast(tr('Salida cancelada.'));
    onCancelled();
  }

  return (
    <Animated.View entering={FadeInDown.duration(220)} style={styles.box} accessibilityLiveRegion="polite">
      <T variant="strong">
        {tr('¿Cancelar la salida del {date}?', { date: `${dayText(date)}, ${hoursText(date)}` })}
      </T>
      {booked > 0 && (
        <T style={{ maxWidth: 560 }}>
          {tr('Plazas reservadas que se cancelarán: {n}. La app no avisa a esas personas: lo verán al abrir Mis reservas.', { n: booked })}
        </T>
      )}
      {needsReason && <ForceMajeureForm value={draft} onChange={setDraft} />}
      <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10 }}>
        <Button
          small
          kind="danger"
          title={tr('Sí, cancelar la salida')}
          disabled={needsReason && !forceMajeure}
          loading={sending}
          onPress={cancel}
        />
        <Button small kind="quiet" title={tr('Mantener')} disabled={sending} onPress={onClose} />
      </View>
    </Animated.View>
  );
}

const styles = StyleSheet.create({
  box: { gap: 14, padding: 18, borderRadius: radius.lg, borderWidth: 1, borderColor: colors.line },
});
