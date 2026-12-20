import Feather from '@expo/vector-icons/Feather';
import { useState } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, Text, TextInput, View } from 'react-native';
import Animated from 'react-native-reanimated';
import { colors, fonts, radius } from '../theme';

/**
 * Piezas pequeñas que se repiten en todas las pantallas: textos, botones, campos... Cambiar una aquí
 * la cambia en toda la aplicación.
 */

export function Icon({ name, size = 20, color = colors.ink }) {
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

/** Texto. "variant" elige el tamaño y "color" uno de los colores de theme.js. */
export function T({ variant = 'body', color = 'ink', style, children, ...props }) {
  const isHeading = variant === 'hero' || variant === 'title' || variant === 'heading';
  const level = { hero: 1, title: 1, heading: 2 }[variant];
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

const pressStyle = { transitionProperty: ['transform', 'backgroundColor'], transitionDuration: 130 };

/**
 * Algo que se puede pulsar y se encoge un poco al hacerlo. Es la base de botones y tarjetas. "style"
 * puede ser una función que recibe { hovered, pressed }.
 */
export function Touch({ children, style, scale = 0.97, containerStyle, disabled, ...props }) {
  const [pressed, setPressed] = useState(false);
  const [hovered, setHovered] = useState(false);
  const state = { pressed, hovered };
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
        style={[pressStyle, { transform: [{ scale: pressed ? scale : 1 }] }, typeof style === 'function' ? style(state) : style]}
      >
        {typeof children === 'function' ? children(state) : children}
      </Animated.View>
    </Pressable>
  );
}

const BUTTONS = {
  primary: { back: colors.primary, hover: colors.primaryDark, text: colors.white },
  quiet: { back: colors.tint, hover: '#E8E8E8', text: colors.ink },
  brand: { back: colors.route, hover: colors.routeDark, text: colors.white },
  danger: { back: colors.dangerTint, hover: '#F8DAD7', text: colors.danger },
  white: { back: colors.white, hover: colors.mist, text: colors.ink },
};

/** Botón. Mientras "loading" es true no se puede volver a pulsar: evita enviar algo dos veces. */
export function Button({ title, icon, kind = 'primary', loading, disabled, small, style, ...props }) {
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
export function IconButton({ name, label, size = 44, color = colors.ink, back = colors.mist, disabled, style, ...props }) {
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
export function Chip({ label, selected, onPress, icon, ...props }) {
  return (
    <Touch
      {...props}
      onPress={onPress}
      aria-pressed={selected}
      style={({ hovered }) => [
        styles.chip,
        hovered && { borderColor: colors.ink },
        // Seleccionada: borde negro y algo más gruesa la letra, sin rellenar. La foto sigue mandando.
        selected && { borderColor: colors.ink, backgroundColor: colors.mist, boxShadow: `inset 0 0 0 1px ${colors.ink}` },
      ]}
    >
      {icon && <Icon name={icon} size={16} />}
      <Text style={[styles.chipText, selected && { fontFamily: fonts.bold }]}>{label}</Text>
    </Touch>
  );
}

/** Campo de texto con su nombre encima y el error debajo. */
export function Field({ label, error, hint, suffix, style, inputStyle, multiline, ...props }) {
  const [focused, setFocused] = useState(false);
  return (
    <View style={[{ gap: 6 }, style]}>
      <T variant="small" style={{ fontFamily: fonts.bold }}>{label}</T>
      <View style={[styles.input, focused && styles.inputFocused, error && { borderColor: colors.danger }]}>
        <TextInput
          accessibilityLabel={label}
          aria-invalid={!!error}
          placeholderTextColor="#717171"
          multiline={multiline}
          {...props}
          onFocus={() => setFocused(true)}
          onBlur={() => setFocused(false)}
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
export function Stepper({ label, hint, value, onChange, min = 1, max = 99, step = 1, format = String }) {
  return (
    <View style={styles.stepper}>
      <View style={{ flex: 1 }}>
        <T variant="strong">{label}</T>
        {hint && <T variant="small" color="soft">{hint}</T>}
      </View>
      <IconButton name="minus" size={40} label={`Menos: ${label}`} disabled={value <= min} onPress={() => onChange(Math.max(min, value - step))} />
      <T variant="strong" style={{ minWidth: 44, textAlign: 'center' }} accessibilityLiveRegion="polite">
        {format(value)}
      </T>
      <IconButton name="plus" size={40} label={`Más: ${label}`} disabled={value >= max} onPress={() => onChange(Math.min(max, value + step))} />
    </View>
  );
}

/** Pantalla o lista vacía: dice qué pasa y qué se puede hacer. */
export function Empty({ icon, title, text, action }) {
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
export function LoadError({ onRetry }) {
  return (
    <Empty
      icon="wifi-off"
      title="No se ha podido cargar"
      text="Comprueba tu conexión y vuelve a intentarlo."
      action={<Button title="Reintentar" onPress={onRetry} />}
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
  buttonSmall: { minHeight: 40, paddingHorizontal: 16 },
  buttonText: { fontFamily: fonts.bold, fontSize: 16 },
  buttonTextSmall: { fontSize: 14 },
  chip: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    minHeight: 40,
    paddingHorizontal: 16,
    borderRadius: radius.full,
    borderWidth: 1,
    borderColor: colors.line,
    backgroundColor: colors.white,
  },
  chipText: { fontFamily: fonts.medium, fontSize: 14, color: colors.ink },
  input: {
    flexDirection: 'row',
    alignItems: 'center',
    borderWidth: 1,
    borderColor: '#B0B0B0',
    borderRadius: radius.md,
    backgroundColor: colors.white,
  },
  inputFocused: { borderColor: colors.ink, boxShadow: `inset 0 0 0 1px ${colors.ink}` },
  inputText: {
    flex: 1,
    minWidth: 0,
    minHeight: 48,
    paddingHorizontal: 14,
    paddingVertical: 12,
    fontFamily: fonts.body,
    fontSize: 16, // por debajo de 16, el iPhone amplía la página al escribir
    color: colors.ink,
    outlineStyle: 'none',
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
