import { useEffect, useRef, useState, type ReactNode } from 'react';
import {
  ActivityIndicator,
  Pressable,
  StyleSheet,
  TextInput,
  View,
  type TextStyle,
  type ViewProps,
} from 'react-native';
import { tr } from '../i18n';
import { colors, fonts, radius, ring, shadow } from '../theme';
import { Icon, T, Touch, type IconName } from './ui';

/**
 * El buscador del mapa: un solo campo para lugares y para tours. Como una palabra puede ser las dos
 * cosas, al escribir ofrece ambas. Intro elige la primera: desde el mundo, ir a un lugar; dentro de una
 * zona, buscar tours en ella. No busca mientras escribes.
 */
export default function MapSearch({
  value,
  placeholder,
  placesFirst,
  loading,
  leading,
  onPlace,
  onTours,
}: {
  value: string;
  placeholder?: string;
  placesFirst?: boolean;
  loading?: boolean;
  leading?: ReactNode;
  onPlace: (text: string) => void;
  onTours: (text: string) => void;
}) {
  const [text, setText] = useState(value);
  const [prevValue, setPrevValue] = useState(value);
  const [open, setOpen] = useState(false);
  const [focused, setFocused] = useState(false);
  const closing = useRef<ReturnType<typeof setTimeout> | undefined>(undefined);

  if (value !== prevValue) {
    setPrevValue(value);
    setText(value);
  }

  useEffect(() => () => clearTimeout(closing.current), []);

  const typed = text.trim();
  const options: { icon: IconName; label: string; run: () => void }[] = [
    {
      icon: 'map-pin',
      label: tr('Ir a «{text}»', { text: typed }),
      run: () => {
        setOpen(false);
        setText(''); // el lugar ya se ve en el mapa: el campo queda libre para buscar en él
        onPlace(typed);
      },
    },
    {
      icon: 'search',
      label: tr('Tours de «{text}»', { text: typed }),
      run: () => {
        setOpen(false);
        onTours(typed);
      },
    },
  ];
  if (!placesFirst) options.reverse();

  function clear() {
    setText('');
    setOpen(false);
    if (value) onTours('');
  }

  return (
    <View role={'search' as ViewProps['role']} style={{ gap: 8 }}>
      <View style={[styles.field, focused && styles.fieldFocused]}>
        {leading ?? <Icon name="search" size={19} />}
        <TextInput
          value={text}
          onChangeText={(next) => {
            setText(next);
            setOpen(true);
          }}
          onSubmitEditing={() => typed && options[0].run()}
          onFocus={() => setFocused(true)}
          // Un respiro: al pulsar una opción el campo pierde el foco antes de que llegue la pulsación.
          onBlur={() => {
            setFocused(false);
            closing.current = setTimeout(() => setOpen(false), 200);
          }}
          accessibilityLabel={tr('Buscar un lugar o un tour')}
          placeholder={placeholder}
          placeholderTextColor={colors.soft}
          autoCapitalize="none"
          autoCorrect={false}
          returnKeyType="search"
          style={styles.input}
        />
        {loading ? (
          <ActivityIndicator size="small" color={colors.ink} />
        ) : (
          text !== '' && (
            <Pressable
              role="button"
              accessibilityLabel={tr('Borrar la búsqueda')}
              hitSlop={13}
              onPress={clear}
              style={styles.clearBtn}
            >
              <Icon name="x" size={18} />
            </Pressable>
          )
        )}
      </View>
      {open && typed !== '' && (
        <View style={styles.menu}>
          {options.map(({ icon, label, run }) => (
            <Touch
              key={icon}
              onPress={run}
              accessibilityLabel={label}
              style={({ hovered }) => [styles.option, hovered && { backgroundColor: colors.mist }]}
            >
              <Icon name={icon} size={17} color={colors.soft} />
              <T variant="strong" numberOfLines={1} style={{ flex: 1 }}>{label}</T>
            </Touch>
          ))}
        </View>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  field: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    height: 52,
    paddingHorizontal: 18,
    borderRadius: radius.full,
    backgroundColor: colors.surface,
    ...shadow,
  },
  fieldFocused: {
    boxShadow: [ring(2, colors.ink)],
  },
  clearBtn: {
    width: 32,
    height: 32,
    alignItems: 'center',
    justifyContent: 'center',
  },
  input: {
    flex: 1,
    minWidth: 0,
    height: '100%',
    padding: 0,
    fontFamily: fonts.body,
    fontSize: 16, // por debajo de 16, el iPhone amplía la página al escribir
    color: colors.ink,
    outlineStyle: 'none' as TextStyle['outlineStyle'],
  },
  menu: { padding: 6, borderRadius: radius.lg, backgroundColor: colors.surface, ...shadow },
  option: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    minHeight: 48,
    paddingHorizontal: 14,
    borderRadius: radius.md,
  },
});
