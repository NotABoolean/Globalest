import { router } from 'expo-router';
import { useRef, useState, type ComponentRef } from 'react';
import { Platform, Pressable, ScrollView, StyleSheet, Switch, View, type ViewStyle } from 'react-native';
import Animated, { FadeInRight } from 'react-native-reanimated';
import { createTour } from '../../api';
import Page from '../../components/Page';
import TourCard, { openTour } from '../../components/TourCard';
import { Button, Chip, Empty, Field, Stepper, T } from '../../components/ui';
import { categoryName, formatMinutes, parseNumber } from '../../format';
import { tr } from '../../i18n';
import PhotoPicker from '../../publish/PhotoPicker';
import RouteEditor, { toStopsPayload, type EditableStop } from '../../publish/RouteEditor';
import SeoHead from '../../seo/SeoHead';
import { useSession } from '../../session';
import { colors, useLayout } from '../../theme';
import { useToast } from '../../toast';
import { toursChanged } from '../../tourCache';

type Draft = {
  stops: EditableStop[];
  name: string;
  description: string;
  categories: string[];
  price: string;
  duration: number;
  capacity: number;
  photos: string[];
  promoted: boolean;
};

type DraftErrors = Partial<Record<'stops' | 'name' | 'description' | 'price', string>>;

const STEPS = 3;
const stepNames = () => [tr('Ruta'), tr('Descripción'), tr('Precio y fotos')];
const SUGGESTED = ['cultura', 'gastronomia', 'naturaleza', 'historia', 'senderismo', 'aventura', 'arte', 'nocturno'];
const MAX_CATEGORIES = 5; // el mismo límite que el backend

const EMPTY: Draft = {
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
function findErrors(step: number, draft: Draft): DraftErrors {
  const errors: DraftErrors = {};
  if (step === 0 && draft.stops.length === 0) {
    errors.stops = tr('Toca el mapa para poner al menos una parada. La primera es el punto de encuentro.');
  }
  if (step === 1) {
    if (!draft.name.trim()) errors.name = tr('Ponle un nombre al tour.');
    if (!draft.description.trim()) errors.description = tr('Cuenta en qué consiste.');
  }
  if (step === 2) {
    const price = parseNumber(draft.price);
    if (price === null) errors.price = tr('Escribe un precio, por ejemplo 25 o 25,50. Si es gratis, 0.');
    else if (price > 100000) errors.price = tr('El precio es demasiado alto.');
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
  const scroll = useRef<ComponentRef<typeof ScrollView>>(null);
  const [step, setStep] = useState(0);
  const [draft, setDraft] = useState<Draft>(EMPTY);
  const [errors, setErrors] = useState<DraftErrors>({});
  const [sending, setSending] = useState(false);

  const change = (changes: Partial<Draft>) => {
    setDraft((d) => ({ ...d, ...changes }));
    setErrors((e) => ({ ...e, ...Object.fromEntries(Object.keys(changes).map((k) => [k, undefined])) }));
  };

  if (ready && !user) {
    return (
      <Page width={760}>
        <SeoHead title={tr('Publicar un tour')} noIndex />
        <Empty
          icon="map"
          title={tr('Comparte tu ruta')}
          text={tr('Marca las paradas en el mapa, cuenta qué se hace en cada una y ponle precio. Para publicar necesitas una cuenta.')}
          action={<Button title={tr('Entrar o crear cuenta')} onPress={() => router.navigate('/cuenta')} />}
        />
      </Page>
    );
  }

  // En hacia delante validamos en orden y paramos en el primer paso incompleto; hacia atrás siempre
  // se deja volver sin bloquear.
  function goTo(next: number) {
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

  // PhotoPicker ya sube y limpia (CDR) cada foto al seleccionarla, así que al llegar a "publicar"
  // solo se mandan sus URLs junto con el resto del formulario.
  async function publish() {
    for (let i = 0; i < STEPS; i++) {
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
        price: parseNumber(draft.price) ?? 0,
        durationMinutes: draft.duration,
        latitude: stops[0].latitude,
        longitude: stops[0].longitude,
        capacity: draft.capacity,
        promoted: draft.promoted,
        categories: draft.categories,
        imageUrls: draft.photos,
        stops,
      });
      toursChanged();
      setDraft(EMPTY);
      setStep(0);
      toast(tr('Tour publicado. Añádele fechas para que se sepa cuándo sales.'));
      openTour(created.id);
    } catch (err) {
      toast(err);
    } finally {
      setSending(false);
    }
  }

  const preview = {
    ...draft,
    name: draft.name || tr('Tu tour'),
    price: parseNumber(draft.price) ?? 0,
    durationMinutes: draft.duration,
    imageUrls: draft.photos,
    authorUsername: user?.username,
  };

  return (
    <Page width={860} scrollRef={scroll}>
      <T variant="title">{tr('Publica tu tour')}</T>
      <Progress step={step} onPress={goTo} />

      <Animated.View key={step} entering={FadeInRight.duration(240)} style={{ gap: 24 }}>
        {step === 0 && (
          <RouteEditor stops={draft.stops} error={errors.stops} onChangeStops={(stops) => change({ stops })} />
        )}

        {step === 1 && (
          <>
            <Field label={tr('Nombre')} value={draft.name} error={errors.name} onChangeText={(name) => change({ name })} maxLength={150} placeholder={tr('Tapas por el Madrid de los Austrias')} />
            <Field label={tr('Descripción')} value={draft.description} error={errors.description} onChangeText={(description) => change({ description })} maxLength={2000} multiline placeholder={tr('Qué se ve, qué incluye, para quién es…')} />
            <Categories selected={draft.categories} onChange={(categories) => change({ categories })} />
          </>
        )}

        {step === 2 && (
          <View style={medium ? { flexDirection: 'row', gap: 48, alignItems: 'flex-start' } : undefined}>
            <View style={[{ gap: 24 }, medium && { flex: 1 }]}>
              <Field label={tr('Precio por persona')} value={draft.price} error={errors.price} onChangeText={(price) => change({ price })} keyboardType="decimal-pad" suffix="€" placeholder="25,50" maxLength={9} />
              <Stepper label={tr('Duración')} value={draft.duration} min={15} max={1440} step={15} format={formatMinutes} onChange={(duration) => change({ duration })} />
              <Stepper label={tr('Personas por grupo')} value={draft.capacity} max={500} onChange={(capacity) => change({ capacity })} />
              <PhotoPicker photos={draft.photos} onChange={(photos) => change({ photos })} />
              {user?.role === 'COMPANY' && (
                <View style={styles.row}>
                  <View style={{ flex: 1 }}>
                    <T variant="strong">{tr('Promocionar')}</T>
                    <T variant="small" color="soft">{tr('Lleva la etiqueta «Promocionado».')}</T>
                  </View>
                  <Switch
                    value={draft.promoted}
                    onValueChange={(promoted) => change({ promoted })}
                    accessibilityLabel={tr('Promocionar')}
                    trackColor={{ true: colors.primary, false: colors.control }}
                    thumbColor={colors.onPrimary}
                    {...(Platform.OS === 'web' ? ({ activeThumbColor: colors.onPrimary } as Record<string, unknown>) : {})}
                  />
                </View>
              )}
            </View>
            <View style={[{ gap: 12, pointerEvents: 'none' }, medium ? { width: 300 } : { marginTop: 28 }]}>
              <T variant="small" color="soft">{tr('Así se verá en Explorar')}</T>
              <TourCard tour={preview} />
            </View>
          </View>
        )}
      </Animated.View>

      <View style={styles.footer}>
        {step > 0 ? <Button kind="quiet" title={tr('Atrás')} disabled={sending} onPress={() => goTo(step - 1)} /> : <View />}
        {step < STEPS - 1 ? (
          <Button title={tr('Continuar')} onPress={() => goTo(step + 1)} />
        ) : (
          <Button title={tr('Publicar tour')} loading={sending} onPress={publish} />
        )}
      </View>
    </Page>
  );
}

/** El avance, dibujado como una ruta: tres paradas unidas por la línea granate. */
function Progress({ step, onPress }: { step: number; onPress: (next: number) => void }) {
  return (
    <View style={{ flexDirection: 'row' }}>
      <View style={styles.track}>
        <Animated.View style={[styles.trackFill, { width: `${(step / (STEPS - 1)) * 100}%` }]} />
      </View>
      {stepNames().map((name, i) => (
        <Pressable
          key={name}
          role="button"
          onPress={() => onPress(i)}
          aria-current={i === step ? 'step' : undefined}
          accessibilityLabel={tr('Paso {n} de {total}: {name}', { n: i + 1, total: STEPS, name })}
          style={{ flex: 1, alignItems: 'center', gap: 6 }}
        >
          <View style={[styles.dot, i <= step && { borderColor: colors.route }, i < step && { backgroundColor: colors.route }]}>
            <T variant="strong" color={i < step ? 'white' : i === step ? 'ink' : 'soft'} style={{ lineHeight: 20 }}>{i + 1}</T>
          </View>
          <T variant="small" color={i === step ? 'ink' : 'soft'} style={{ textAlign: 'center' }}>{name}</T>
        </Pressable>
      ))}
    </View>
  );
}

/** Categorías: unas sugeridas para marcar y un campo para añadir otra. */
function Categories({ selected, onChange }: { selected: readonly string[]; onChange: (next: string[]) => void }) {
  const [text, setText] = useState('');
  const full = selected.length >= MAX_CATEGORIES;
  const all = [...new Set([...SUGGESTED, ...selected])];

  function toggle(name: string) {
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
        <T variant="strong">{tr('Categorías')}</T>
        <T variant="small" color="soft">{tr('Elige hasta {max}. Llevas {n}.', { max: MAX_CATEGORIES, n: selected.length })}</T>
      </View>
      <View style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8 }}>
        {all.map((name) => (
          <Chip key={name} label={categoryName(name)} selected={selected.includes(name)} disabled={full && !selected.includes(name)} onPress={() => toggle(name)} />
        ))}
      </View>
      {!full && (
        <View style={{ flexDirection: 'row', gap: 10, alignItems: 'flex-end' }}>
          <Field label={tr('Otra categoría')} value={text} onChangeText={setText} onSubmitEditing={add} maxLength={50} style={{ flex: 1, maxWidth: 280 }} />
          <Button kind="quiet" title={tr('Añadir')} disabled={!text.trim()} onPress={add} />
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
    left: `${50 / STEPS}%`,
    right: `${50 / STEPS}%`,
    height: 4,
    backgroundColor: colors.line,
  } as ViewStyle,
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
    backgroundColor: colors.page,
    alignItems: 'center',
    justifyContent: 'center',
  },
});
