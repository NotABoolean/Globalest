import { createContext, use, useCallback, useEffect, useState, type ReactNode } from 'react';
import { Pressable, StyleSheet, Text } from 'react-native';
import Animated, { FadeInDown, FadeOut } from 'react-native-reanimated';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import type { FieldViolation } from './api';
import { tr } from './i18n';
import { colors, fonts, radius, shadow, useLayout } from './theme';

type Notice = { id: number; isError: boolean; text: string; details: string[] };
export type ShowToast = (what: unknown) => void;

let nextNoticeId = 1;

/**
 * Avisos breves con cola FIFO para no pisar errores consecutivos. Uso: const toast = useToast();
 * toast('Reserva cancelada') o toast(error).
 */
const ToastContext = createContext<ShowToast>(() => {});
export const useToast = (): ShowToast => use(ToastContext);

export function ToastProvider({ children }: { children: ReactNode }) {
  const [queue, setQueue] = useState<Notice[]>([]);
  const insets = useSafeAreaInsets();
  const { wide } = useLayout();
  const notice = queue[0] ?? null;

  const dismiss = useCallback((id: number) => {
    setQueue((items) => items.filter((item) => item.id !== id));
  }, []);

  const show = useCallback<ShowToast>((what) => {
    const isError = typeof what !== 'string'; // lo que no es un texto es un fallo, aunque no sea un Error
    const text = !isError
      ? what
      : what instanceof Error
        ? what.message
        : tr('Algo ha fallado en el servidor. Inténtalo otra vez.');
    const violations =
      what instanceof Error && 'violations' in what && Array.isArray(what.violations)
        ? (what.violations as FieldViolation[])
        : [];
    const details = violations.map((v) => v.message);
    const entry: Notice = { id: nextNoticeId++, isError, text, details };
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
            {notice.details.map((detail, i) => (
              <Text key={`${i}-${detail}`} style={[styles.detail, notice.isError && styles.onError]}>{detail}</Text>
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
