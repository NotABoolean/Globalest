import { View } from 'react-native';
import type { CancellationCategory, ForceMajeureInput } from '../api';
import { Chip, Field, T } from '../components/ui';
import { tr } from '../i18n';
import { categoryText } from './cancelText';

export type ForceMajeureDraft = { category: CancellationCategory | null; note: string };
export const NO_REASON: ForceMajeureDraft = { category: null, note: '' };

const CATEGORIES: readonly CancellationCategory[] = ['WEATHER', 'SAFETY', 'AUTHORITY', 'PERSONAL', 'OTHER'];

/** Lo que se envía al servidor, o null si falta elegir el motivo o explicar «Otro motivo». */
export function toForceMajeure({ category, note }: ForceMajeureDraft): ForceMajeureInput | null {
  const text = note.trim();
  if (!category || (category === 'OTHER' && !text)) return null;
  return text ? { category, note: text } : { category };
}

/** El motivo que hay que dar para cancelar con menos de 7 días. */
export default function ForceMajeureForm({
  value,
  onChange,
}: {
  value: ForceMajeureDraft;
  onChange: (next: ForceMajeureDraft) => void;
}) {
  return (
    <View style={{ gap: 14 }}>
      <T style={{ maxWidth: 560 }}>
        {tr('Faltan menos de 7 días. Solo se puede cancelar por causa mayor, y el motivo queda registrado.')}
      </T>
      <View role="group" aria-label={tr('Motivo')} style={{ flexDirection: 'row', flexWrap: 'wrap', gap: 8 }}>
        {CATEGORIES.map((category) => {
          const label = categoryText(category) ?? category;
          return (
            <Chip
              key={category}
              label={label}
              accessibilityLabel={label}
              selected={value.category === category}
              onPress={() => onChange({ ...value, category })}
            />
          );
        })}
      </View>
      {value.category && (
        <Field
          label={value.category === 'OTHER' ? tr('Cuéntalo en una frase') : tr('Cuéntalo en una frase (opcional)')}
          hint={tr('Esta nota no se enseña a los viajeros.')}
          value={value.note}
          maxLength={500}
          onChangeText={(note) => onChange({ ...value, note })}
        />
      )}
    </View>
  );
}
