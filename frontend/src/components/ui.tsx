import Feather from '@expo/vector-icons/Feather';
import { useState, type ComponentProps, type ReactNode } from 'react';
import {
  ActivityIndicator,
  Pressable,
  StyleSheet,
  Text,
  TextInput,
  View,
  type ColorValue,
  type PressableProps,
  type StyleProp,
  type TextInputProps,
  type TextStyle,
  type ViewStyle,
} from 'react-native';
import Animated from 'react-native-reanimated';
import { tr } from '../i18n';
import { colors, fonts, isWeb, radius, ring, type ColorName, type ThemeColor } from '../theme';

export type IconName = ComponentProps<typeof Feather>['name'];
export type TextVariant = keyof typeof VARIANTS;
export type ButtonKind = keyof typeof BUTTONS;
export type TouchState = { pressed: boolean; hovered: boolean };

/**
 * Piezas pequeñas que se repiten en todas las pantallas: textos, botones, campos... Cambiar una aquí
 * la cambia en toda la aplicación.
 */

export function Icon({
  name,
  size = 20,
  color = colors.ink,
}: {
  name: IconName;
  size?: number;
  color?: ThemeColor;
}) {
  // El icono es solo un dibujo: los lectores de pantalla se lo saltan.
  return <Feather name={name} size={size} color={color} aria-hidden importantForAccessibility="no" />;
}

// Android recorta lo que se sale de la línea: "lineHeight" deja sitio para la «¿» y la «y».
const VARIANTS = {
  hero: { fontFamily: fonts.display, fontSize: 46, lineHeight: 56, letterSpacing: -1 },
  title: { fontFamily: fonts.display, fontSize: 30, lineHeight: 38, letterSpacing: -0.5 },
  heading: { fontFamily: fonts.display, fontSize: 22, lineHeight: 29, letterSpacing: -0.2 },
  strong: { fontFamily: fonts.bold, fontSize: 16, lineHeight: 22 },
  body: { fontFamily: fonts.body, fontSize: 16, lineHeight: 25 },
  small: { fontFamily: fonts.body, fontSize: 14, lineHeight: 20 },
};

const HEADING_LEVELS: Partial<Record<TextVariant, number>> = { hero: 1, title: 1, heading: 2 };

/** Texto. "variant" elige el tamaño y "color" uno de los colores de theme.ts. */
export function T({
  variant = 'body',
  color = 'ink',
  style,
  children,
  ...props
}: ComponentProps<typeof Text> & { variant?: TextVariant; color?: ColorName }) {
  const isHeading = variant === 'hero' || variant === 'title' || variant === 'heading';
  const level = HEADING_LEVELS[variant];
  return (
    <Text
      role={isHeading ? 'heading' : undefined}
      aria-level={level}
      style={[VARIANTS[variant], { color: colors[color] }, style]}
      {...props}
    >
      {children}
    </Text>
  );
}

// El fondo solo cambia al pasar el ratón. Fuera de la web no se anima: Reanimated no entiende los colores dinámicos.
const pressStyle = {
  transitionProperty: isWeb ? ['transform', 'backgroundColor'] : 'transform',
  transitionDuration: 130,
};

type TouchProps = Omit<PressableProps, 'style' | 'children'> & {
  children?: ReactNode | ((state: TouchState) => ReactNode);
  style?: StyleProp<ViewStyle> | ((state: TouchState) => StyleProp<ViewStyle>);
  scale?: number;
  containerStyle?: StyleProp<ViewStyle>;
};

/**
 * Algo que se puede pulsar y se encoge un poco al hacerlo. Es la base de botones y tarjetas. "style"
 * puede ser una función que recibe { hovered, pressed }.
 */
export function Touch({ children, style, scale = 0.97, containerStyle, disabled, ...props }: TouchProps) {
  const [pressed, setPressed] = useState(false);
  const [hovered, setHovered] = useState(false);
  const state: TouchState = { pressed, hovered };
  return (
    <Pressable
      role="button"
      {...props}
      disabled={disabled}
      style={containerStyle}
      onPressIn={() => setPressed(true)}
      onPressOut={() => setPressed(false)}
      onHoverIn={(e) => {
        setHovered(true);
        props.onHoverIn?.(e);
      }}
      onHoverOut={(e) => {
        setHovered(false);
        props.onHoverOut?.(e);
      }}
    >
      <Animated.View
        style={[
          pressStyle,
          { transform: [{ scale: pressed ? scale : 1 }] },
          typeof style === 'function' ? style(state) : style,
        ]}
      >
        {typeof children === 'function' ? children(state) : children}
      </Animated.View>
    </Pressable>
  );
}

const BUTTONS = {
  primary: { back: colors.primary, hover: colors.primaryDark, text: colors.onPrimary },
  quiet: { back: colors.tint, hover: colors.press, text: colors.ink },
  brand: { back: colors.action, hover: colors.actionPress, text: colors.white },
  danger: { back: colors.dangerTint, hover: colors.dangerPress, text: colors.danger },
  white: { back: colors.surface, hover: colors.mist, text: colors.ink },
};

/** Botón. Mientras "loading" es true no se puede volver a pulsar: evita enviar algo dos veces. */
export function Button({
  title,
  icon,
  kind = 'primary',
  loading,
  disabled,
  small,
  style,
  ...props
}: Omit<TouchProps, 'style' | 'children'> & {
  title?: string;
  icon?: IconName;
  kind?: ButtonKind;
  loading?: boolean;
  disabled?: boolean;
  small?: boolean;
  style?: StyleProp<ViewStyle>;
}) {
  const look = BUTTONS[kind];
  const off = disabled || loading;
  return (
    <Touch
      {...props}
      disabled={off}
      aria-busy={loading || undefined}
      accessibilityLabel={props.accessibilityLabel ?? title}
      containerStyle={style}
      style={({ hovered }) => [
        styles.button,
        small && styles.buttonSmall,
        { backgroundColor: hovered && !off ? look.hover : look.back, opacity: disabled ? 0.45 : 1 },
      ]}
    >
      {loading ? (
        <ActivityIndicator size="small" color={look.text} />
      ) : (
        icon && <Icon name={icon} size={18} color={look.text} />
      )}
      {title && <Text style={[styles.buttonText, small && styles.buttonTextSmall, { color: look.text }]}>{title}</Text>}
    </Touch>
  );
}

/** Botón redondo con solo un icono. "label" es lo que leen los lectores de pantalla. */
export function IconButton({
  name,
  label,
  size = 44,
  color = colors.ink,
  back = colors.mist,
  disabled,
  style,
  ...props
}: Omit<TouchProps, 'style' | 'children'> & {
  name: IconName;
  label: string;
  size?: number;
  color?: ThemeColor;
  back?: ColorValue;
  disabled?: boolean;
  style?: StyleProp<ViewStyle>;
}) {
  return (
    <Touch
      {...props}
      disabled={disabled}
      accessibilityLabel={label}
      scale={0.92}
      containerStyle={style}
      style={{
        width: size,
        height: size,
        borderRadius: radius.full,
        alignItems: 'center',
        justifyContent: 'center',
        backgroundColor: back,
        opacity: disabled ? 0.35 : 1,
      }}
    >
      <Icon name={name} size={size * 0.45} color={color} />
    </Touch>
  );
}

/** Etiqueta que se marca y se desmarca: categorías, opciones... */
export function Chip({
  label,
  selected,
  onPress,
  icon,
  ...props
}: Omit<TouchProps, 'style' | 'children'> & {
  label: string;
  selected?: boolean;
  onPress?: PressableProps['onPress'];
  icon?: IconName;
}) {
  return (
    <Touch
      {...props}
      onPress={onPress}
      aria-pressed={selected}
      style={({ hovered }) => [
        styles.chip,
        hovered && { borderColor: colors.ink },
        // Seleccionada: borde negro y algo más gruesa la letra, sin rellenar. La foto sigue mandando.
        selected && { borderColor: colors.ink, backgroundColor: colors.mist, boxShadow: [ring(1, colors.ink, true)] },
      ]}
    >
      {icon && <Icon name={icon} size={16} />}
      <Text style={[styles.chipText, selected && { fontFamily: fonts.bold }]}>{label}</Text>
    </Touch>
  );
}

/** Campo de texto con su nombre encima y el error debajo. */
export function Field({
  label,
  error,
  hint,
  suffix,
  style,
  inputStyle,
  multiline,
  ...props
}: Omit<TextInputProps, 'style'> & {
  label: string;
  error?: string | null;
  hint?: string | null;
  suffix?: string | null;
  style?: StyleProp<ViewStyle>;
  inputStyle?: StyleProp<TextStyle>;
}) {
  const [focused, setFocused] = useState(false);
  return (
    <View style={[{ gap: 6 }, style]}>
      <T variant="small" style={{ fontFamily: fonts.bold }}>{label}</T>
      <View style={[styles.input, focused && styles.inputFocused, error ? { borderColor: colors.danger } : null]}>
        <TextInput
          accessibilityLabel={label}
          aria-invalid={!!error}
          placeholderTextColor={colors.soft}
          multiline={multiline}
          {...props}
          onFocus={(e) => {
            setFocused(true);
            props.onFocus?.(e);
          }}
          onBlur={(e) => {
            setFocused(false);
            props.onBlur?.(e);
          }}
          style={[styles.inputText, multiline && { minHeight: 110, textAlignVertical: 'top' }, inputStyle]}
        />
        {suffix && <T variant="small" color="soft" style={{ paddingRight: 14 }}>{suffix}</T>}
      </View>
      {error ? (
        <T variant="small" color="danger" accessibilityLiveRegion="polite">{error}</T>
      ) : (
        hint && <T variant="small" color="soft">{hint}</T>
      )}
    </View>
  );
}

/** Número con botones de menos y más. */
export function Stepper({
  label,
  hint,
  value,
  onChange,
  min = 1,
  max = 99,
  step = 1,
  format = String,
}: {
  label: string;
  hint?: string | null;
  value: number;
  onChange: (next: number) => void;
  min?: number;
  max?: number;
  step?: number;
  format?: (value: number) => string;
}) {
  return (
    <View style={styles.stepper}>
      <View style={{ flex: 1 }}>
        <T variant="strong">{label}</T>
        {hint && <T variant="small" color="soft">{hint}</T>}
      </View>
      <IconButton
        name="minus"
        size={44}
        label={tr('Menos: {name}', { name: label })}
        disabled={value <= min}
        onPress={() => onChange(Math.max(min, value - step))}
      />
      <T variant="strong" style={{ minWidth: 44, textAlign: 'center' }} accessibilityLiveRegion="polite">
        {format(value)}
      </T>
      <IconButton
        name="plus"
        size={44}
        label={tr('Más: {name}', { name: label })}
        disabled={value >= max}
        onPress={() => onChange(Math.min(max, value + step))}
      />
    </View>
  );
}

/** Elegir una opción entre pocas, todas a la vista. "options" son { id, label }. */
export function Choice<Id extends string | null = string>({
  label,
  options,
  value,
  onChange,
}: {
  label: string;
  options: readonly { id: Id; label: string }[];
  value: Id;
  onChange: (id: Id) => void;
}) {
  return (
    <View style={{ gap: 8 }}>
      <T variant="small" style={{ fontFamily: fonts.bold }}>{label}</T>
      <View role="radiogroup" aria-label={label} style={styles.choice}>
        {options.map((option) => {
          const selected = option.id === value;
          return (
            <Touch
              key={option.id ?? 'auto'}
              role="radio"
              aria-checked={selected}
              accessibilityLabel={option.label}
              onPress={() => !selected && onChange(option.id)}
              containerStyle={{ flex: 1 }}
              style={({ hovered }) => [
                styles.choiceItem,
                hovered && { backgroundColor: colors.press },
                selected && styles.choiceOn,
              ]}
            >
              <Text numberOfLines={1} style={[styles.chipText, selected && { fontFamily: fonts.bold }]}>
                {option.label}
              </Text>
            </Touch>
          );
        })}
      </View>
    </View>
  );
}

/**
 * Elegir una opción entre muchas: enseña solo la elegida y, al pulsarla, abre la lista debajo. Empuja lo que viene
 * después en vez de flotar encima, así que cabe igual en un menú que en una pantalla, con dos opciones o con diez.
 */
export function Dropdown<Id extends string>({
  label,
  options,
  value,
  onChange,
}: {
  label: string;
  options: readonly { id: Id; label: string }[];
  value: Id;
  onChange: (id: Id) => void;
}) {
  const [open, setOpen] = useState(false);
  const current = options.find((option) => option.id === value)?.label;
  return (
    <View style={{ gap: 8 }}>
      <T variant="small" style={{ fontFamily: fonts.bold }}>{label}</T>
      <View style={styles.dropdown}>
        <Touch
          scale={0.99}
          aria-expanded={open}
          accessibilityLabel={`${label}: ${current}`}
          onPress={() => setOpen(!open)}
          style={({ hovered }) => [styles.dropdownItem, styles.choiceOn, hovered && { backgroundColor: colors.press }]}
        >
          <Text numberOfLines={1} style={[styles.chipText, { flex: 1, fontFamily: fonts.bold }]}>{current}</Text>
          <Icon name={open ? 'chevron-up' : 'chevron-down'} size={18} color={colors.soft} />
        </Touch>
        {open && (
          <View role="radiogroup" aria-label={label}>
            {options.map((option) => {
              const selected = option.id === value;
              return (
                <Touch
                  key={option.id}
                  scale={0.99}
                  role="radio"
                  aria-checked={selected}
                  accessibilityLabel={option.label}
                  onPress={() => {
                    setOpen(false);
                    if (!selected) onChange(option.id);
                  }}
                  style={({ hovered }) => [styles.dropdownItem, hovered && { backgroundColor: colors.press }]}
                >
                  <Text numberOfLines={1} style={[styles.chipText, { flex: 1 }, selected && { fontFamily: fonts.bold }]}>
                    {option.label}
                  </Text>
                  {selected && <Icon name="check" size={18} />}
                </Touch>
              );
            })}
          </View>
        )}
      </View>
    </View>
  );
}

/** Pantalla o lista vacía: dice qué pasa y qué se puede hacer. */
export function Empty({
  icon,
  title,
  text,
  action,
}: {
  icon: IconName;
  title: string;
  text?: string | null;
  action?: ReactNode;
}) {
  return (
    <View style={styles.empty}>
      <View style={styles.emptyIcon}><Icon name={icon} size={26} color={colors.primary} /></View>
      <T variant="heading" style={{ textAlign: 'center' }}>{title}</T>
      {text && <T color="soft" style={{ textAlign: 'center', maxWidth: 420 }}>{text}</T>}
      {action && <View style={{ marginTop: 8 }}>{action}</View>}
    </View>
  );
}

/** Lo que se enseña cuando algo no se ha podido descargar: nunca se confunde con una lista vacía. */
export function LoadError({ onRetry }: { onRetry: () => void }) {
  return (
    <Empty
      icon="wifi-off"
      title={tr('No se ha podido cargar')}
      text={tr('Comprueba tu conexión y vuelve a intentarlo.')}
      action={<Button title={tr('Reintentar')} onPress={onRetry} />}
    />
  );
}

const styles = StyleSheet.create({
  button: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'center',
    gap: 8,
    minHeight: 48,
    paddingHorizontal: 22,
    borderRadius: 10,
  },
  buttonSmall: { minHeight: 44, paddingHorizontal: 16 },
  buttonText: { fontFamily: fonts.bold, fontSize: 16 },
  buttonTextSmall: { fontSize: 14 },
  chip: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    minHeight: 44,
    paddingHorizontal: 16,
    borderRadius: radius.full,
    borderWidth: 1,
    borderColor: colors.control,
    backgroundColor: colors.surface,
  },
  choice: { flexDirection: 'row', gap: 4, padding: 4, borderRadius: radius.md, backgroundColor: colors.tint },
  choiceItem: { minHeight: 44, alignItems: 'center', justifyContent: 'center', paddingHorizontal: 6, borderRadius: radius.sm },
  choiceOn: { backgroundColor: colors.surface, boxShadow: [ring(1, colors.control, true)] },
  dropdown: { gap: 4, padding: 4, borderRadius: radius.md, backgroundColor: colors.tint },
  dropdownItem: { flexDirection: 'row', alignItems: 'center', gap: 8, minHeight: 44, paddingHorizontal: 12, borderRadius: radius.sm },
  chipText: { fontFamily: fonts.medium, fontSize: 14, color: colors.ink },
  input: {
    flexDirection: 'row',
    alignItems: 'center',
    borderWidth: 1,
    borderColor: colors.control,
    borderRadius: radius.md,
    backgroundColor: colors.surface,
  },
  inputFocused: { borderColor: colors.ink, boxShadow: [ring(1, colors.ink, true)] },
  inputText: {
    flex: 1,
    minWidth: 0,
    minHeight: 48,
    paddingHorizontal: 14,
    paddingVertical: 12,
    fontFamily: fonts.body,
    fontSize: 16, // por debajo de 16, el iPhone amplía la página al escribir
    color: colors.ink,
    outlineStyle: 'none' as TextStyle['outlineStyle'],
  },
  stepper: { flexDirection: 'row', alignItems: 'center', gap: 10 },
  empty: { alignItems: 'center', gap: 8, paddingVertical: 56, paddingHorizontal: 20 },
  emptyIcon: {
    width: 64,
    height: 64,
    borderRadius: 32,
    marginBottom: 8,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: colors.tint,
  },
});
