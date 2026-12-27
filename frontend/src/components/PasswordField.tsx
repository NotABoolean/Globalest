import { useState, type ComponentProps } from 'react';
import { StyleSheet, View } from 'react-native';
import Animated from 'react-native-reanimated';
import { tr } from '../i18n';
import { passwordStrength, strengthText, type PasswordLevel } from '../passwordStrength';
import { colors, type ThemeColor } from '../theme';
import { Chip, Field, T } from './ui';

/**
 * Campo de contraseña con su botón para verla. "isNew" es para elegir una, y enseña lo segura que es; si no, es para
 * escribir la que tienes. "personal" son los datos de la cuenta: una contraseña que los lleve dentro vale menos.
 */
export default function PasswordField({
  isNew,
  personal,
  field,
  label = tr('Contraseña'),
  onSubmit,
}: {
  isNew?: boolean;
  personal?: readonly string[];
  field?: Partial<ComponentProps<typeof Field>>;
  label?: string;
  onSubmit?: ComponentProps<typeof Field>['onSubmitEditing'];
}) {
  const [visible, setVisible] = useState(false);
  return (
    <View style={{ gap: 8 }}>
      <Field
        label={label}
        placeholder={isNew ? tr('Mejor una frase que recuerdes que una palabra rara') : tr('Tu contraseña')}
        {...field}
        secureTextEntry={!visible}
        maxLength={128}
        autoCapitalize="none"
        // Al hacerla visible, el corrector podría cambiarla, aprenderla o mandarla fuera para revisarla.
        autoCorrect={false}
        spellCheck={false}
        autoComplete={isNew ? 'new-password' : 'current-password'}
        onSubmitEditing={onSubmit}
      />
      {isNew && <Strength password={field?.value ?? ''} personal={personal} hideText={!!field?.error} />}
      <View style={{ alignItems: 'flex-start' }}>
        <Chip
          label={visible ? tr('Ocultar contraseña') : tr('Ver contraseña')}
          icon={visible ? 'eye-off' : 'eye'}
          onPress={() => setVisible(!visible)}
        />
      </View>
    </View>
  );
}

const LEVEL_COLOR: Record<PasswordLevel, ThemeColor> = {
  empty: colors.line,
  short: colors.star, // aún se está escribiendo: el rojo es para lo que hay que cambiar
  guessable: colors.danger,
  fair: colors.star,
  good: colors.ok,
  strong: colors.ok,
};

/** La barra crece con cada letra que cuesta adivinar. El texto dice lo mismo: el color solo no basta. */
function Strength({ password, personal, hideText }: { password: string; personal?: readonly string[]; hideText: boolean }) {
  const { level, fill } = passwordStrength(password, personal);
  const percent = Math.round(fill * 100);
  return (
    <View style={{ gap: 6 }}>
      <View
        role="progressbar"
        aria-label={tr('Seguridad de la contraseña')}
        aria-valuemin={0}
        aria-valuemax={100}
        aria-valuenow={percent}
        aria-valuetext={strengthText(level)}
        style={styles.track}
      >
        <Animated.View style={[styles.fill, { width: `${percent}%`, backgroundColor: LEVEL_COLOR[level] }]} />
      </View>
      {!hideText && <T variant="small" color="soft" accessibilityLiveRegion="polite">{strengthText(level)}</T>}
    </View>
  );
}

const styles = StyleSheet.create({
  track: { height: 6, borderRadius: 3, overflow: 'hidden', backgroundColor: colors.line },
  fill: { height: 6, borderRadius: 3, transitionProperty: ['width', 'backgroundColor'], transitionDuration: 200 },
});
