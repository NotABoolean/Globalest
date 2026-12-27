import { useState } from 'react';
import { Pressable, StyleSheet, View } from 'react-native';
import { DEMO_MODE } from '../api';
import { resetDemoState } from '../demo/demoApi';
import { tr } from '../i18n';
import { colors, fonts, isWeb, radius, useLayout } from '../theme';
import { useToast } from '../toast';
import { clearTourCache } from '../tourCache';
import { Icon, T } from './ui';

/**
 * Aviso discreto que solo aparece cuando EXPO_PUBLIC_DEMO_MODE=true.
 * Deja claro a startups o compradores que la demo corre en local en el navegador
 * y que existe un backend real detrás. Se puede reiniciar o cerrar en cualquier momento.
 */
export default function DemoBanner() {
  const [hidden, setHidden] = useState(false);
  const { width } = useLayout();
  const toast = useToast();

  if (!DEMO_MODE || hidden) return null;

  function reset() {
    resetDemoState();
    clearTourCache();
    if (isWeb && typeof window !== 'undefined') {
      window.location.reload();
    } else {
      toast(tr('Demo reiniciada con los datos iniciales.'));
    }
  }

  return (
    <View style={styles.bar} accessibilityRole="region" accessibilityLabel={tr('Modo demo')}>
      <View style={styles.dot} />
      <T variant="small" numberOfLines={2} style={styles.text}>
        <T variant="small" style={styles.bold}>{tr('Modo demo')}</T>
        {/* En el móvil no cabe entero y le quitaría sitio a la pantalla. */}
        {width >= 480 && ` · ${tr('Datos locales en tu navegador')}`}
        {width >= 800 && ` · ${tr('Backend real: {stack}', { stack: 'Java 25 + PostGIS + Redis' })}`}
      </T>
      <Pressable role="button" accessibilityLabel={tr('Reiniciar datos de la demo')} hitSlop={8} onPress={reset} style={styles.btn}>
        <Icon name="rotate-ccw" size={14} color={colors.ink} />
        <T variant="small" style={styles.btnText}>{tr('Reiniciar')}</T>
      </Pressable>
      <Pressable
        role="button"
        accessibilityLabel={tr('Ocultar aviso de demo')}
        hitSlop={8}
        onPress={() => setHidden(true)}
        style={styles.close}
      >
        <Icon name="x" size={16} color={colors.soft} />
      </Pressable>
    </View>
  );
}

const styles = StyleSheet.create({
  bar: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 10,
    paddingHorizontal: 14,
    paddingVertical: 8,
    backgroundColor: colors.mist,
    borderTopWidth: 1,
    borderBottomWidth: 1,
    borderColor: colors.line,
  },
  dot: {
    width: 8,
    height: 8,
    borderRadius: radius.full,
    backgroundColor: colors.route,
  },
  text: {
    flex: 1,
    fontSize: 13,
    lineHeight: 18,
    color: colors.soft,
  },
  bold: {
    fontFamily: fonts.bold,
    fontSize: 13,
    lineHeight: 18,
    color: colors.ink,
  },
  btn: {
    flexDirection: 'row',
    alignItems: 'center',
    gap: 5,
    paddingHorizontal: 10,
    paddingVertical: 5,
    borderRadius: radius.full,
    borderWidth: 1,
    borderColor: colors.line,
    backgroundColor: colors.surface,
  },
  btnText: {
    fontFamily: fonts.bold,
    fontSize: 12,
    lineHeight: 16,
    color: colors.ink,
  },
  close: {
    width: 28,
    height: 28,
    alignItems: 'center',
    justifyContent: 'center',
  },
});
