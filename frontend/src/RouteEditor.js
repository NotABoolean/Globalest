import { Platform, Pressable, StyleSheet, Text, TextInput, View } from 'react-native';
import RouteMap from './RouteMap';

export const MAX_STOPS = 20;

let nextStopId = 1;

/** Seis decimales equivalen a unos 10 cm: de sobra para una parada. */
const round = (value) => Number(value.toFixed(6));

/**
 * Prepara las paradas para el backend: quita el id interno, convierte las coordenadas en números y
 * pone "Parada 3" a las que no tienen nombre.
 */
export function toStopsPayload(stops) {
  return stops.map((stop, index) => ({
    name: stop.name.trim() || `Parada ${index + 1}`,
    description: stop.description.trim() || null,
    latitude: Number(stop.latitude),
    longitude: Number(stop.longitude),
  }));
}

/**
 * Editor de la ruta de un tour: el mapa arriba y la lista de paradas debajo.
 *
 * La lista "stops" es la única fuente de verdad: el número de cada parada es su lugar en ella. El
 * mapa y la lista solo piden cambios, y los dos se repintan con el resultado.
 */
export default function RouteEditor({ stops, onChangeStops, center, onError }) {
  function addStop(lat, lon, index = stops.length) {
    if (stops.length >= MAX_STOPS) {
      onError(new Error(`Un tour no puede tener más de ${MAX_STOPS} paradas.`));
      return;
    }
    const stop = {
      id: nextStopId++,
      name: '',
      description: '',
      latitude: round(lat),
      longitude: round(lon),
    };
    onChangeStops([...stops.slice(0, index), stop, ...stops.slice(index)]);
  }

  function updateStop(index, changes) {
    onChangeStops(stops.map((stop, i) => (i === index ? { ...stop, ...changes } : stop)));
  }

  function removeStop(index) {
    onChangeStops(stops.filter((_, i) => i !== index));
  }

  /** Sube o baja una parada un puesto, intercambiándola con su vecina. */
  function swapStop(index, step) {
    const target = index + step;
    if (target < 0 || target >= stops.length) return;
    const next = [...stops];
    [next[index], next[target]] = [next[target], next[index]];
    onChangeStops(next);
  }

  return (
    <View style={styles.wrapper}>
      <Text style={styles.title}>
        Ruta del tour · {stops.length}/{MAX_STOPS} paradas
      </Text>
      <Text style={styles.help}>
        Haz clic en el mapa para añadir paradas. Arrastra un número para moverlo, o la línea para
        cambiar el camino. La parada 1 es el lugar de encuentro.
      </Text>

      <RouteMap
        editable
        stops={stops}
        center={center}
        onAddStop={addStop}
        onMoveStop={(index, lat, lon) =>
          updateStop(index, { latitude: round(lat), longitude: round(lon) })
        }
      />

      {Platform.OS !== 'web' && (
        <Pressable style={styles.btn} onPress={() => addStop(center[0], center[1])}>
          <Text style={styles.btnText}>Añadir parada</Text>
        </Pressable>
      )}

      {stops.map((stop, index) => (
        <View key={stop.id} style={styles.row}>
          <Text style={styles.number}>{index + 1}</Text>
          <View style={styles.fields}>
            <TextInput
              style={styles.input}
              value={stop.name}
              onChangeText={(name) => updateStop(index, { name })}
              placeholder={`Parada ${index + 1}`}
              placeholderTextColor="#94a3b8"
              accessibilityLabel={`Nombre de la parada ${index + 1}`}
              maxLength={150}
            />
            <TextInput
              style={styles.input}
              value={stop.description}
              onChangeText={(description) => updateStop(index, { description })}
              placeholder="Qué se hace aquí (opcional)"
              placeholderTextColor="#94a3b8"
              accessibilityLabel={`Descripción de la parada ${index + 1}`}
              maxLength={1000}
            />
            {/* En el móvil aún no hay mapa: las coordenadas se escriben a mano. */}
            {Platform.OS !== 'web' && (
              <View style={styles.actions}>
                {['latitude', 'longitude'].map((field) => (
                  <TextInput
                    key={field}
                    style={[styles.input, styles.fields]}
                    value={String(stop[field])}
                    onChangeText={(value) => updateStop(index, { [field]: value })}
                    keyboardType="numbers-and-punctuation"
                    accessibilityLabel={`${field === 'latitude' ? 'Latitud' : 'Longitud'} de la parada ${index + 1}`}
                  />
                ))}
              </View>
            )}
          </View>
          <View style={styles.actions}>
            <Pressable
              style={[styles.btn, index === 0 && styles.btnOff]}
              disabled={index === 0}
              onPress={() => swapStop(index, -1)}
              accessibilityLabel={`Subir la parada ${index + 1}`}
            >
              <Text style={styles.btnText}>↑</Text>
            </Pressable>
            <Pressable
              style={[styles.btn, index === stops.length - 1 && styles.btnOff]}
              disabled={index === stops.length - 1}
              onPress={() => swapStop(index, 1)}
              accessibilityLabel={`Bajar la parada ${index + 1}`}
            >
              <Text style={styles.btnText}>↓</Text>
            </Pressable>
            <Pressable
              style={[styles.btn, styles.btnDanger]}
              onPress={() => removeStop(index)}
              accessibilityLabel={`Quitar la parada ${index + 1}`}
            >
              <Text style={styles.btnText}>✕</Text>
            </Pressable>
          </View>
        </View>
      ))}
    </View>
  );
}

const styles = StyleSheet.create({
  wrapper: { gap: 8 },
  title: { fontSize: 15, fontWeight: '700', color: '#0f172a' },
  help: { fontSize: 13, color: '#475569' },
  row: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 8,
    padding: 8,
    backgroundColor: '#ffffff',
    borderWidth: 1,
    borderColor: '#e2e8f0',
    borderRadius: 8,
  },
  number: {
    width: 28,
    height: 28,
    lineHeight: 28,
    borderRadius: 14,
    overflow: 'hidden',
    backgroundColor: '#0f172a',
    color: '#ffffff',
    fontSize: 13,
    fontWeight: '700',
    textAlign: 'center',
  },
  fields: { flex: 1, minWidth: 0, gap: 4 },
  input: {
    borderWidth: 1,
    borderColor: '#cbd5e1',
    borderRadius: 6,
    paddingHorizontal: 8,
    paddingVertical: 6,
    fontSize: 14,
    color: '#0f172a',
  },
  actions: { flexDirection: 'row', gap: 4 },
  btn: {
    alignSelf: 'flex-start',
    backgroundColor: '#334155',
    paddingHorizontal: 10,
    paddingVertical: 6,
    borderRadius: 6,
  },
  btnOff: { opacity: 0.3 },
  btnDanger: { backgroundColor: '#dc2626' },
  btnText: { color: '#ffffff', fontSize: 13, fontWeight: '700' },
});
