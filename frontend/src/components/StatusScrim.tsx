import { StatusBar } from 'expo-status-bar';
import { useCallback, useState } from 'react';
import { View, type NativeScrollEvent, type NativeSyntheticEvent } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { colors, useTheme } from '../theme';

/**
 * Cuida la franja del móvil donde salen la hora y la batería. Mientras se ve la cabecera, el contenido
 * llega hasta arriba; al pasarla, se pone un fondo blanco para que no se mezclen las letras.
 *
 * Uso: const { past, onScroll } = usePast(alturaDeLaCabecera); y <StatusScrim past={past} />.
 */
export function usePast(height: number) {
  const [past, setPast] = useState(false);
  const onScroll = useCallback(
    (e: NativeSyntheticEvent<NativeScrollEvent>) => setPast(e.nativeEvent.contentOffset.y > height),
    [height],
  );
  return { past, onScroll };
}

export default function StatusScrim({ past, darkHeader }: { past: boolean; darkHeader?: boolean }) {
  const insets = useSafeAreaInsets();
  const isDark = useTheme() === 'dark';
  return (
    <>
      <StatusBar style={isDark || (darkHeader && !past) ? 'light' : 'dark'} />
      {past && (
        <View
          style={{
            position: 'absolute',
            top: 0,
            left: 0,
            right: 0,
            height: insets.top,
            backgroundColor: colors.page,
          }}
        />
      )}
    </>
  );
}
