import { router } from 'expo-router';
import { useRef, useState } from 'react';
import { Pressable, StyleSheet, Switch, View } from 'react-native';
import Animated, { FadeInRight } from 'react-native-reanimated';
import { createTour } from '../../api';
import Page from '../../components/Page';
import TourCard, { openTour } from '../../components/TourCard';
import { Button, Chip, Empty, Field, Stepper, T } from '../../components/ui';
import { capitalize, formatMinutes, parseNumber } from '../../format';
import PhotoPicker from '../../publish/PhotoPicker';
import RouteEditor, { toStopsPayload } from '../../publish/RouteEditor';
import { useSession } from '../../session';
import { colors, useLayout } from '../../theme';
import { useToast } from '../../toast';

const STEPS = ['Ruta', 'Descripción', 'Precio y fotos'];
const SUGGESTED = ['cultura', 'gastronomia', 'naturaleza', 'historia', 'senderismo', 'aventura', 'arte', 'nocturno'];
const MAX_CATEGORIES = 5; // el mismo límite que el backend

const EMPTY = {
  stops: [],
  name: '',
  description: '',
  categories: [],
  price: '',
  duration: 120,
  capacity: 10,
  photos: [],
  promoted: false,
};

/** Revisa un paso y devuelve sus errores: { campo: 'qué falta' }. Vacío si todo está bien. */
function findErrors(step, draft) {
  const errors = {};
  if (step === 0 && draft.stops.length === 0) {
    errors.stops = 'Toca el mapa para poner al menos una parada. La primera es el punto de encuentro.';
  }
  if (step === 1) {
    if (!draft.name.trim()) errors.name = 'Ponle un nombre al tour.';
    if (!draft.description.trim()) errors.description = 'Cuenta en qué consiste.';
  }
  if (step === 2) {
    const price = parseNumber(draft.price);
    if (price === null) errors.price = 'Escribe un precio, por ejemplo 25 o 25,50. Si es gratis, 0.';
    else if (price > 100000) errors.price = 'El precio es demasiado alto.';
  }
  return errors;
}

/**
 * Publicar un tour en tres pasos. "draft" guarda todo lo rellenado, así que se puede ir adelante y
 * atrás, o cambiar de pestaña, sin perder nada.
 */
export default function Publish() {
  const { user, ready } = useSession();
  const { medium } = useLayout();
  const toast = useToast();
  const scroll = useRef(null);
  const [step, setStep] = useState(0);
  const [draft, setDraft] = useState(EMPTY);
  const [errors, setErrors] = useState({});
  const [sending, setSending] = useState(false);

  const change = (changes) => {
    setDraft((d) => ({ ...d, ...changes }));
    setErrors((e) => ({ ...e, ...Object.fromEntries(Object.keys(changes).map((k) => [k, undefined])) }));
  };

  if (ready && !user) {
    return (
      <Page width={760}>
        <Empty
          icon="map"
          title="Comparte tu ruta"
          text="Marca las paradas en el mapa, cuenta qué se hace en cada una y ponle precio. Para publicar necesitas una cuenta."
          action={<Button title="Entrar o crear cuenta" onPress={() => router.navigate('/cuenta')} />}
        />
      </Page>
    );
  }

  function goTo(next) {
    // Hacia atrás siempre se puede; hacia delante, solo si los pasos anteriores están bien.
    for (let i = step; i < next; i++) {
      const found = findErrors(i, draft);
      if (Object.keys(found).length) {
        setErrors(found);
        setStep(i);
        return;
      }
    }
    setErrors({});
    setStep(next);
    scroll.current?.scrollTo({ y: 0, animated: true });
  }

  async function publish() {
    for (let i = 0; i < STEPS.length; i++) {
      const found = findErrors(i, draft);
      if (Object.keys(found).length) {
        setErrors(found);
        setStep(i);
        return;
      }
    }
    setSending(true);
    try {
      const stops = toStopsPayload(draft.stops);
      const created = await createTour({
        name: draft.name.trim(),
        description: draft.description.trim(),
        price: parseNumber(draft.price),
        durationMinutes: draft.duration,
        latitude: stops[0].latitude,
        longitude: stops[0].longitude,
        capacity: draft.capacity,
        promoted: draft.promoted,
        categories: draft.categories,
        imageUrls: draft.photos,
        stops,
      });
      setDraft(EMPTY);
      setStep(0);
      toast('Tour publicado. Añádele fechas para que se sepa cuándo sales.');
      openTour(created.id);
    } catch (err) {
      toast(err);
    } finally {
      setSending(false);
    }
  }

  const preview = {
    ...draft,
    name: draft.name || 'Tu tour',
    price: parseNumber(draft.price) ?? 0,
    durationMinutes: draft.duration,
    imageUrls: draft.photos,
    authorUsername: user?.username,
  };

  return (
    <Page width={860} scrollRef={scroll}>
      <T variant="title">Publica tu tour</T>
      <Progress step={step} onPress={goTo} />

      <Animated.View key={step} entering={FadeInRight.duration(240)} style={{ gap: 24 }}>
        {step === 0 && (
          <RouteEditor stops={draft.stops} error={errors.stops} onChangeStops={(stops) => change({ stops })} />
        )}

        {step === 1 && (
          <>
            <Field label="Nombre" value={draft.name} error={errors.name} onChangeText={(name) => change({ name })} maxLength={150} placeholder="Tapas por el Madrid de los Austrias" />
            <Field label="Descripción" value={draft.description} error={errors.description} onChangeText={(description) => change({ description })} maxLength={2000} multiline placeholder="Qué se ve, qué incluye, para quién es…" />
            <Categories selected={draft.categories} onChange={(categories) => change({ categories })} />
          </>
        )}

        {step === 2 && (
          <View style={medium && { flexDirection: 'row', gap: 48, alignItems: 'flex-start' }}>
            <View style={[{ gap: 24 }, medium && { flex: 1 }]}>
              <Field label="Precio por persona" value={draft.price} error={errors.price} onChangeText={(price) => change({ price })} keyboardType="decimal-pad" suffix="€" placeholder="25,50" maxLength={9} />
              <Stepper label="Duración" value={draft.duration} min={15} max={1440} step={15} format={formatMinutes} onChange={(duration) => change({ duration })} />
              <Stepper label="Personas por grupo" value={draft.capacity} max={500} onChange={(capacity) => change({ capacity })} />
              <PhotoPicker photos={draft.photos} onChange={(photos) => change({ photos })} />
              {user?.role === 'COMPANY' && (
                <View style={styles.row}>
                  <View style={{ flex: 1 }}>
                    <T variant="strong">Promocionar</T>
                    <T variant="small" color="soft">Lleva la etiqueta «Promocionado».</T>
                  </View>
                  <Switch
                    value={draft.promoted}
                    onValueChange={(promoted) => change({ promoted })}
                    accessibilityLabel="Promocionar"
                    trackColor={{ true: colors.primary, false: '#B0B0B0' }}
                    thumbColor={colors.white}
                    activeThumbColor={colors.white}
                  />
                </View>
              )}
            </View>
            <View style={[{ gap: 12, pointerEvents: 'none' }, medium ? { width: 300 } : { marginTop: 28 }]}>
              <T variant="small" color="soft">Así se verá en Explorar</T>
              <TourCard tour={preview} />
            </View>
          </View>
        )}
      </Animated.View>

      <View style={styles.footer}>
        {step > 0 ? <Button kind="quiet" title="Atrás" disabled={sending} onPress={() => goTo(step - 1)} /> : <View />}
        {step < STEPS.length - 1 ? (
          <Button title="Continuar" onPress={() => goTo(step + 1)} />
        ) : (
          <Button title="Publicar tour" loading={sending} onPress={publish} />
        )}
      </View>
    </Page>
  );
}

/** El avance, dibujado como una ruta: tres paradas unidas por la línea naranja. */
function Progress({ step, onPress }) {
  return (
    <View style={{ flexDirection: 'row' }}>
      <View style={styles.track}>
        <Animated.View style={[styles.trackFill, { width: `${(step / (STEPS.length - 1)) * 100}%` }]} />
      </View>
      {STEPS.map((name, i) => (
        <Pressable
          key={name}
          role="button"
          onPress={() => onPress(i)}
          aria-current={i === step ? 'step' : undefined}
          accessibilityLabel={`Paso ${i + 1} de ${STEPS.length}: ${name}`}
          style={{ flex: 1, alignItems: 'center', gap: 6 }}
        >
          <View style={[styles.dot, i <= step && { borderColor: colors.route }, i < step && { backgroundColor: colors.route }]}>
            <T variant="strong" color={i <= step ? 'ink' : 'soft'} style={{ lineHeight: 20 }}>{i + 1}</T>
          </View>
          <T variant="small" color={i === step ? 'ink' : 'soft'} style={{ textAlign: 'center' }}>{name}</T>
        </Pressable>
      ))}
    </View>
  );
}

/** Categorías: unas sugeridas para marcar y un campo para añadir otra. */
function Categories({ selected, onChange }) {
  const [text, setText] = useState('');
  const full = selected.length >= MAX_CATEGORIES;
  const all = [...new Set([...SUGGESTED, ...selected])];

  function toggle(name) {
    if (selected.includes(name)) onChange(selected.filter((c) => c !== name));
    else if (!full) onChange([...selected, name]);
  }

  function add() {
    const name = text.trim().toLowerCase();
    if (name && !selected.includes(name)) toggle(name);
    setText('');
  }

  return (
    <View style={{ gap: 12 }}>
      <View>
        <T variant="strong">Categorías</T>
        <T variant="small" color="soft">Elige hasta {MAX_CATEGORIES}. Llevas {selected.length}.</T>
      </View>
      <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8 }}>
        {all.map((name) => (
          <Chip key={name} label={capitalize(name)} selected={selected.includes(name)} disabled={full && !selected.includes(name)} onPress={() => toggle(name)} />
        ))}
      </View>
      {!full && (
        <View style={{ flexDirection: 'row', gap: 10, alignItems: 'flex-end' }}>
          <Field label="Otra categoría" value={text} onChangeText={setText} onSubmitEditing={add} maxLength={50} style={{ flex: 1, maxWidth: 280 }} />
          <Button kind="quiet" title="Añadir" disabled={!text.trim()} onPress={add} />
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  row: { flexDirection: 'row', alignItems: 'center', gap: 16 },
  footer: {
    flexDirection: 'row',
    justifyContent: 'space-between',
    paddingTop: 20,
    borderTopWidth: 1,
    borderTopColor: colors.line,
  },
  // Va del centro del primer paso al centro del último.
  track: {
    position: 'absolute',
    top: 15,
    left: `${50 / STEPS.length}%`,
    right: `${50 / STEPS.length}%`,
    height: 4,
    backgroundColor: colors.line,
  },
  trackFill: {
    height: 4,
    backgroundColor: colors.route,
    transitionProperty: 'width',
    transitionDuration: 300,
  },
  dot: {
    width: 34,
    height: 34,
    borderRadius: 17,
    borderWidth: 4,
    borderColor: colors.line,
    backgroundColor: colors.white,
    alignItems: 'center',
    justifyContent: 'center',
  },
});
