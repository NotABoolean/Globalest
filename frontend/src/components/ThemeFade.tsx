import { useEffect, useState } from 'react';
import { StyleSheet } from 'react-native';
import Animated, { useAnimatedStyle, useReducedMotion, useSharedValue, withDelay, withTiming } from 'react-native-reanimated';
import { setLanguage, type LanguageId } from '../i18n';
import { writePref } from '../prefs';
import { restartIntoSettings } from '../restart';
import { applyTheme, isWeb, LIVE_THEME, palettes, useTheme, type ThemeName } from '../theme';

type SwapFn = () => void | Promise<void>;
type CoverFn = (swap: SwapFn, next?: ThemeName | null) => void | Promise<void>;

const wait = (ms: number) => new Promise<void>((done) => setTimeout(done, ms));
const run: CoverFn = (swap) => swap();
let cover: CoverFn = run; // la pone el componente de abajo mientras está en pantalla

/** Guarda el tema elegido y pasa a él sin destellos. "theme" es 'light', 'dark' o null (automático). */
export async function changeTheme(theme: ThemeName | null): Promise<void> {
  writePref('tema', theme);
  if (isWeb) applyTheme(theme); // las variables CSS ya cambian poco a poco
  else await cover(() => (LIVE_THEME ? applyTheme(theme) : restartIntoSettings()), theme);
}

/** Guarda el idioma elegido y pasa a él debajo del velo, sin recargar ni volver a abrir la aplicación. */
export async function changeLanguage(language: LanguageId): Promise<void> {
  writePref('idioma', language);
  await cover(async () => {
    setLanguage(language);
    await wait(120); // lo que tardan en dibujarse las pantallas con los textos nuevos
  });
}

/**
 * Un velo para lo que cambia de golpe: el idioma y, en el móvil, los colores del sistema. Sube hasta el fondo
 * del tema, se cambia debajo y se retira.
 */
export default function ThemeFade() {
  const theme = useTheme();
  const reducedMotion = useReducedMotion();
  const [color, setColor] = useState<string | null>(null);
  const opacity = useSharedValue(0);
  const fade = useAnimatedStyle(() => ({ opacity: opacity.value }));

  useEffect(() => {
    if (reducedMotion) return undefined;
    cover = async (swap, next) => {
      setColor(palettes[next ?? theme].page); // en automático no se sabe cuál toca hasta cambiar
      opacity.value = withTiming(1, { duration: 160 });
      await wait(190);
      await swap();
      opacity.value = withDelay(60, withTiming(0, { duration: 260 }));
      await wait(350);
      setColor(null);
    };
    return () => {
      cover = run;
    };
  }, [theme, reducedMotion, opacity]);

  return color ? <Animated.View style={[StyleSheet.absoluteFill, { backgroundColor: color }, fade]} aria-hidden /> : null;
}
