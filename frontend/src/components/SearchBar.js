import { useState } from 'react';
import { Pressable, StyleSheet, Text, TextInput, View } from 'react-native';
import { colors, fonts, radius, shadow, useLayout } from '../theme';
import { Button, Icon } from './ui';

/**
 * El buscador: dónde y qué. "Dónde" vacío significa todo el mundo. No busca mientras escribes, sino
 * al pulsar Buscar o Intro.
 */
export default function SearchBar({ place, text, loading, onSearch }) {
  const { medium } = useLayout();
  const [where, setWhere] = useState(place);
  const [what, setWhat] = useState(text);
  const submit = () => onSearch({ where: where.trim(), what: what.trim() });

  return (
    <View style={[styles.bar, medium ? styles.barWide : styles.barTall]} role="search">
      <Slot
        icon="map-pin"
        label="Dónde"
        value={where}
        onChangeText={setWhere}
        placeholder="Todo el mundo"
        onSubmitEditing={submit}
        style={medium && styles.slotWide}
      />
      <View style={medium ? styles.lineTall : styles.lineWide} />
      <Slot
        icon="search"
        label="Qué"
        value={what}
        onChangeText={setWhat}
        placeholder="Tapas, senderismo…"
        onSubmitEditing={submit}
        style={medium && styles.slotWide}
      />
      <Button title="Buscar" loading={loading} onPress={submit} style={{ margin: medium ? 8 : 10 }} />
    </View>
  );
}

function Slot({ icon, label, style, ...input }) {
  const [focused, setFocused] = useState(false);
  return (
    <View style={[styles.slot, style, focused && { backgroundColor: colors.mist }]}>
      <Icon name={icon} size={20} color={colors.sea} />
      <View style={{ flex: 1, minWidth: 0 }}>
        <Text style={styles.label}>{label}</Text>
        <TextInput
          {...input}
          accessibilityLabel={label}
          placeholderTextColor="#6B828A"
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
          style={{ padding: 8 }}
        >
          <Icon name="x" size={18} color={colors.soft} />
        </Pressable>
      )}
    </View>
  );
}

const styles = StyleSheet.create({
  bar: { backgroundColor: colors.white, ...shadow },
  barWide: { flexDirection: 'row', alignItems: 'center', borderRadius: radius.full, maxWidth: 760 },
  barTall: { borderRadius: radius.lg },
  slotWide: { flex: 1 },
  slot: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 12,
    paddingLeft: 22,
    paddingRight: 10,
    minHeight: 66,
    borderRadius: 33,
  },
  label: { fontFamily: fonts.bold, fontSize: 14, color: colors.ink },
  input: {
    width: '100%',
    padding: 0,
    minHeight: 24,
    fontFamily: fonts.body,
    fontSize: 16,
    color: colors.ink,
    outlineStyle: 'none',
  },
  lineTall: { width: 1, height: 34, backgroundColor: colors.line },
  lineWide: { height: 1, marginHorizontal: 20, backgroundColor: colors.line },
});
