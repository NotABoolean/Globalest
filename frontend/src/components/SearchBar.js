import { useState } from 'react';
import { ActivityIndicator, Pressable, StyleSheet, Text, TextInput, View } from 'react-native';
import { colors, fonts, radius, useLayout } from '../theme';
import { Button, Icon, Touch } from './ui';

/**
 * El buscador: dónde y qué. "Dónde" vacío significa todo el mundo. No busca mientras escribes, sino
 * al pulsar Buscar o Intro. En pantallas anchas es una píldora con un botón redondo de lupa; en el
 * móvil, una tarjeta con los dos campos uno encima del otro.
 */
export default function SearchBar({ place, text, loading, onSearch }) {
  const { medium } = useLayout();
  const [where, setWhere] = useState(place);
  const [what, setWhat] = useState(text);
  const submit = () => onSearch({ where: where.trim(), what: what.trim() });

  return (
    <View style={[styles.bar, medium ? styles.barWide : styles.barTall]} role="search">
      <Slot
        label="Dónde"
        value={where}
        onChangeText={setWhere}
        placeholder="Buscar destinos"
        onSubmitEditing={submit}
        style={medium && styles.slotWide}
      />
      <View style={medium ? styles.lineTall : styles.lineWide} />
      <Slot
        label="Qué"
        value={what}
        onChangeText={setWhat}
        placeholder="Tapas, senderismo, kayak…"
        onSubmitEditing={submit}
        style={medium && styles.slotWide}
      />
      {medium ? (
        <Touch
          accessibilityLabel="Buscar"
          aria-busy={loading || undefined}
          disabled={loading}
          onPress={submit}
          scale={0.92}
          containerStyle={{ margin: 8 }}
          style={({ hovered }) => [styles.go, hovered && { backgroundColor: colors.routeDark }]}
        >
          {loading ? <ActivityIndicator size="small" color={colors.white} /> : <Icon name="search" size={20} color={colors.white} />}
        </Touch>
      ) : (
        <Button kind="brand" icon="search" title="Buscar" loading={loading} onPress={submit} style={{ margin: 12, marginTop: 4 }} />
      )}
    </View>
  );
}

function Slot({ label, style, ...input }) {
  const [focused, setFocused] = useState(false);
  return (
    <View style={[styles.slot, style, focused && styles.slotFocused]}>
      <View style={{ flex: 1, minWidth: 0 }}>
        <Text style={styles.label}>{label}</Text>
        <TextInput
          {...input}
          accessibilityLabel={label}
          placeholderTextColor="#717171"
          autoCapitalize="none"
          autoCorrect={false}
          returnKeyType="search"
          onFocus={() => setFocused(true)}
          onBlur={() => setFocused(false)}
          style={styles.input}
        />
      </View>
      {input.value !== '' && (
        <Pressable
          role="button"
          accessibilityLabel={`Borrar ${label}`}
          hitSlop={8}
          onPress={() => input.onChangeText('')}
          style={styles.clear}
        >
          <Icon name="x" size={14} />
        </Pressable>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  bar: {
    backgroundColor: colors.white,
    borderWidth: 1,
    borderColor: colors.line,
    boxShadow: '0 3px 12px rgba(0, 0, 0, 0.1)',
  },
  barWide: { flexDirection: 'row', alignItems: 'center', borderRadius: radius.full, width: '100%', maxWidth: 780 },
  barTall: { borderRadius: radius.lg },
  slotWide: { flex: 1 },
  slot: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    paddingLeft: 28,
    paddingRight: 12,
    minHeight: 64,
    borderRadius: 32,
  },
  slotFocused: { backgroundColor: colors.mist },
  label: { fontFamily: fonts.display, fontSize: 13, color: colors.ink },
  input: {
    width: '100%',
    padding: 0,
    minHeight: 24,
    fontFamily: fonts.body,
    fontSize: 16, // por debajo de 16, el iPhone amplía la página al escribir
    color: colors.ink,
    outlineStyle: 'none',
  },
  clear: {
    width: 26,
    height: 26,
    borderRadius: 13,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: colors.tint,
  },
  go: {
    width: 50,
    height: 50,
    borderRadius: 25,
    alignItems: 'center',
    justifyContent: 'center',
    backgroundColor: colors.route,
  },
  lineTall: { width: 1, height: 32, backgroundColor: colors.line },
  lineWide: { height: 1, marginHorizontal: 20, backgroundColor: colors.line },
});
