import { router } from 'expo-router';
import { useState } from 'react';
import { StyleSheet, View, type LayoutChangeEvent } from 'react-native';
import { withdrawTour, type TourOccurrence } from '../api';
import { Button, T } from '../components/ui';
import { tr } from '../i18n';
import { colors } from '../theme';
import { useToast } from '../toast';
import { invalidateTour, toursChanged } from '../tourCache';
import { needsForceMajeure, upcoming } from './departures';
import ForceMajeureForm, { NO_REASON, toForceMajeure } from './ForceMajeureForm';

/**
 * Eliminar un tour; solo lo ve su autor. Pide confirmación en el mismo sitio y, antes de decir que sí,
 * cuenta cuántas plazas reservadas se van a cancelar. "onAsk" avisa de que la pregunta ya está dibujada:
 * va al final de la página, así que hay que deslizar hasta ella. Si alguien sale en menos de 7 días, pide el
 * motivo, como al cancelar una fecha suelta.
 */
export default function DeleteTour({
  tour,
  dates,
  onAsk,
  onStale,
}: {
  tour: { id: string };
  dates: readonly TourOccurrence[] | null | undefined;
  onAsk?: (event: LayoutChangeEvent) => void;
  onStale?: () => void;
}) {
  const toast = useToast();
  const [asking, setAsking] = useState(false);
  const [sending, setSending] = useState(false);
  const [draft, setDraft] = useState(NO_REASON);
  const [refused, setRefused] = useState(false);
  const next = upcoming(dates ?? []);
  const booked = next.reduce((total, d) => total + d.capacity - d.availableSeats, 0);
  const needsReason = refused || next.some((d) => needsForceMajeure(d));
  const forceMajeure = needsReason ? toForceMajeure(draft) : null;

  async function remove() {
    setSending(true);
    try {
      await withdrawTour(tour.id, forceMajeure ?? undefined);
      invalidateTour(tour.id);
      toursChanged();
      toast(tr('Tour eliminado.'));
      router.dismissTo('/cuenta');
    } catch (err) {
      if (err instanceof Error && 'code' in err && err.code === 'FORCE_MAJEURE_REQUIRED') {
        setRefused(true);
        onStale?.(); // alguien ha reservado: hay que enseñar las plazas de ahora
      }
      toast(err);
      setSending(false);
    }
  }

  if (!asking) {
    return (
      <View style={styles.box}>
        <Button small kind="danger" icon="trash-2" title={tr('Eliminar tour')} onPress={() => setAsking(true)} style={{ alignSelf: 'flex-start' }} />
      </View>
    );
  }
  // "key": sin ella se aprovecharía la caja del botón y onLayout no avisaría.
  return (
    <View key="ask" style={styles.box} accessibilityLiveRegion="polite" onLayout={onAsk}>
      <T variant="heading">{tr('¿Eliminar este tour?')}</T>
      <T color="soft" style={{ maxWidth: 560 }}>
        {tr('Dejará de verse, con sus fechas y opiniones. No se puede deshacer.')}
      </T>
      {(booked > 0 || !dates) && (
        <T style={{ maxWidth: 560 }}>
          {dates
            ? tr('Plazas reservadas que se cancelarán: {n}. La app no avisa a esas personas: lo verán al abrir Mis reservas.', { n: booked })
            : tr('Si tiene reservas próximas, se cancelarán.')}
        </T>
      )}
      {needsReason && <ForceMajeureForm value={draft} onChange={setDraft} />}
      <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 10 }}>
        <Button small kind="danger" title={tr('Sí, eliminar')} disabled={needsReason && !forceMajeure} loading={sending} onPress={remove} />
        <Button small kind="quiet" title={tr('Mantener')} disabled={sending} onPress={() => setAsking(false)} />
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  box: { gap: 12, paddingTop: 28, borderTopWidth: 1, borderTopColor: colors.line },
});
