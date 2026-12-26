import { createContext, use, useCallback, useEffect, useState } from 'react';
import { Pressable, StyleSheet, Text } from 'react-native';
import Animated, { FadeInDown, FadeOut } from 'react-native-reanimated';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { tr } from './i18n';
import { colors, fonts, radius, shadow, useLayout } from './theme';

let nextNoticeId = 1;

/**
 * Avisos breves con cola FIFO para no pisar errores consecutivos. Uso: const toast = useToast();
 * toast('Reserva cancelada') o toast(error).
 */
const ToastContext = createContext(() => {});
export const useToast = () => use(ToastContext);

export function ToastProvider({ children }) {
  const [queue, setQueue] = useState([]);
  const insets = useSafeAreaInsets();
  const { wide } = useLayout();
  const notice = queue[0] ?? null;

  const dismiss = useCallback((id) => {
    setQueue((items) => items.filter((item) => item.id !== id));
  }, []);

  const show = useCallback((what) => {
    const isError = what instanceof Error;
    const details = isError ? (what.violations ?? []).map((v) => v.message) : [];
    const entry = { id: nextNoticeId++, isError, text: isError ? what.message : what, details };
    setQueue((items) => [...items.slice(-2), entry]);
  }, []);

  // Los errores se quedan más tiempo: suelen necesitar una segunda lectura.
  useEffect(() => {
    if (!notice) return undefined;
    const timer = setTimeout(() => dismiss(notice.id), notice.isError ? 8000 : 4000);
    return () => clearTimeout(timer);
  }, [notice, dismiss]);

  return (
    <ToastContext value={show}>
      {children}
      {notice && (
        <Animated.View
          key={notice.id}
          entering={FadeInDown.duration(220)}
          exiting={FadeOut.duration(150)}
          style={[styles.wrap, { bottom: wide ? 28 : insets.bottom + 84 }]}
          role={notice.isError ? 'alert' : 'status'}
          accessibilityLiveRegion={notice.isError ? 'assertive' : 'polite'}
        >
          <Pressable
            onPress={() => dismiss(notice.id)}
            accessibilityLabel={`${notice.text}. ${tr('Pulsa para cerrar')}`}
            style={[styles.toast, notice.isError && styles.error]}
          >
            <Text style={[styles.text, notice.isError && styles.onError]}>{notice.text}</Text>
            {notice.details.map((detail) => (
              <Text key={detail} style={[styles.detail, notice.isError && styles.onError]}>{detail}</Text>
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
    backgroundColor: colors.primary,
    borderRadius: radius.md,
    paddingHorizontal: 18,
    paddingVertical: 14,
    gap: 2,
    ...shadow,
  },
  error: { backgroundColor: colors.dangerFill },
  onError: { color: colors.white },
  text: { color: colors.onPrimary, fontFamily: fonts.medium, fontSize: 15, lineHeight: 21 },
  detail: { color: colors.onPrimary, fontFamily: fonts.body, fontSize: 14, lineHeight: 20 },
});
