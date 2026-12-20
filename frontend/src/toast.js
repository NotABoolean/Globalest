import { createContext, use, useCallback, useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text } from 'react-native';
import Animated, { FadeInDown, FadeOut } from 'react-native-reanimated';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { colors, fonts, radius, shadow } from './theme';

/**
 * Avisos breves en la parte baja de la pantalla. Uso: const toast = useToast();
 * toast('Reserva cancelada') o toast(error).
 */
const ToastContext = createContext(() => {});
export const useToast = () => use(ToastContext);

export function ToastProvider({ children }) {
  const [notice, setNotice] = useState(null);
  const insets = useSafeAreaInsets();

  const show = useCallback((what) => {
    const isError = what instanceof Error;
    const details = isError ? (what.violations ?? []).map((v) => v.message) : [];
    setNotice({ id: Date.now(), isError, text: isError ? what.message : what, details });
  }, []);

  // Los errores se quedan más tiempo: suelen necesitar una segunda lectura.
  useEffect(() => {
    if (!notice) return undefined;
    const timer = setTimeout(() => setNotice(null), notice.isError ? 8000 : 4000);
    return () => clearTimeout(timer);
  }, [notice]);

  return (
    <ToastContext value={show}>
      {children}
      {notice && (
        <Animated.View
          key={notice.id}
          entering={FadeInDown.duration(220)}
          exiting={FadeOut.duration(150)}
          style={[styles.wrap, { bottom: insets.bottom + 84 }]}
          accessibilityLiveRegion="polite"
        >
          <Pressable
            onPress={() => setNotice(null)}
            accessibilityLabel={`${notice.text}. Pulsa para cerrar`}
            style={[styles.toast, notice.isError && styles.error]}
          >
            <Text style={styles.text}>{notice.text}</Text>
            {notice.details.map((detail) => (
              <Text key={detail} style={styles.detail}>{detail}</Text>
            ))}
          </Pressable>
        </Animated.View>
      )}
    </ToastContext>
  );
}

const styles = StyleSheet.create({
  wrap: { position: 'absolute', left: 16, right: 16, alignItems: 'center', pointerEvents: 'box-none' },
  toast: {
    maxWidth: 520,
    backgroundColor: colors.ink,
    borderRadius: radius.md,
    paddingHorizontal: 18,
    paddingVertical: 14,
    gap: 2,
    ...shadow,
  },
  error: { backgroundColor: colors.danger },
  text: { color: colors.white, fontFamily: fonts.medium, fontSize: 15, lineHeight: 21 },
  detail: { color: colors.white, fontFamily: fonts.body, fontSize: 14, lineHeight: 20 },
});
