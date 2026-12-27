import type { ComponentProps, ReactNode } from 'react';
import { ScrollView, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { colors, MAX_WIDTH, useLayout } from '../theme';

/** Hoja con desplazamiento y márgenes iguales para todas las pantallas sencillas. */
export default function Page({
  children,
  width = MAX_WIDTH,
  refreshControl,
  scrollRef,
}: {
  children: ReactNode;
  width?: number;
  refreshControl?: ComponentProps<typeof ScrollView>['refreshControl'];
  scrollRef?: ComponentProps<typeof ScrollView>['ref'];
}) {
  const { wide, gutter } = useLayout();
  const insets = useSafeAreaInsets();
  return (
    <ScrollView
      ref={scrollRef}
      // El margen de arriba va fuera del desplazamiento: nada pasa por debajo de la hora del móvil.
      style={{ flex: 1, marginTop: wide ? 0 : insets.top, backgroundColor: colors.page }}
      keyboardShouldPersistTaps="handled"
      automaticallyAdjustKeyboardInsets
      refreshControl={refreshControl}
    >
      <View
        style={{
          width: '100%',
          maxWidth: width + gutter * 2,
          alignSelf: 'center',
          paddingHorizontal: gutter,
          paddingTop: wide ? 48 : 24,
          paddingBottom: 72,
          gap: 24,
        }}
      >
        {children}
      </View>
    </ScrollView>
  );
}
