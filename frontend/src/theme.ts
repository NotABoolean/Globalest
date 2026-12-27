import { useSyncExternalStore } from 'react';
import {
  Appearance,
  DynamicColorIOS,
  Platform,
  useWindowDimensions,
  type BoxShadowValue,
  type ColorValue,
} from 'react-native';
import { readPref } from './prefs';

/**
 * El aspecto de toda la aplicación en un solo sitio. Si quieres cambiar un color o un tamaño,
 * cámbialo aquí y se actualiza en todas las pantallas.
 */
const light = {
  ink: '#222222', // textos
  soft: '#595959', // textos secundarios (WCAG AA >= 5,7:1 incluso sobre press)
  line: '#DDDDDD', // separadores decorativos
  control: '#767676', // borde de campos y controles interactivos (WCAG 1.4.11 >= 4,5:1)
  page: '#FFFFFF', // el fondo de la pantalla
  surface: '#FFFFFF', // lo que va encima: tarjetas, hojas, campos y botones claros
  mist: '#F7F7F7', // fondos suaves
  tint: '#F2F2F2', // fondo de iconos y huecos sin foto
  press: '#E8E8E8', // lo mismo, al pasar el ratón
  primary: '#222222', // botones principales y lo seleccionado: casi negro, para que mande la foto
  primaryDark: '#000000',
  onPrimary: '#FFFFFF', // texto encima de "primary"
  route: '#7B1126', // granate de marca: el punto del logo, la ruta y los pines
  routeText: '#7B1126', // cuando es letra o icono
  action: '#7B1126', // cuando es el botón de la acción principal, con el texto en blanco
  actionPress: '#5C0B1B', // ese botón al pasar el ratón
  star: '#B37700', // estrellas de puntuación (WCAG 1.4.11 >= 3,4:1 sobre blanco y mist)
  danger: '#B3261E',
  dangerFill: '#B3261E', // fondo de los avisos de error, con el texto en blanco
  dangerTint: '#FCEBE9',
  dangerPress: '#F8DAD7',
  ok: '#1B7A4B',
  okTint: '#E5F4EB',
  sky: '#FAFAFA', // el espacio detrás del globo: blanco, con las estrellas en negro
  skyCore: '#FFFFFF', // ese espacio, justo detrás del globo
  brand: '#111111', // el negro del logo, un poco más oscuro que el de los textos
  edge: 'rgba(56, 56, 56, 0)', // el borde de las sombras: solo se ve en oscuro
  shade: 'rgba(0, 0, 0, 0.12)',
  shadeSmall: 'rgba(0, 0, 0, 0.12)',
};

// En oscuro lo que está más cerca es más claro: página, tarjeta y botón. El granate sube de tono, porque
// el de siempre no se distingue sobre negro.
const dark: Record<PaletteColorName, string> = {
  ink: '#F5F5F5',
  soft: '#B4B4B4',
  line: '#383838',
  control: '#868686',
  page: '#0D0D0D',
  surface: '#1C1C1C',
  mist: '#242424',
  tint: '#2A2A2A',
  press: '#383838',
  primary: '#F5F5F5',
  primaryDark: '#D6D6D6',
  onPrimary: '#111111',
  route: '#C4304D',
  routeText: '#F07A8D',
  action: '#9E2039',
  actionPress: '#B82A47',
  star: '#F2B84B',
  danger: '#FFB3A6',
  dangerFill: '#B3261E',
  dangerTint: '#4A1D18',
  dangerPress: '#5C2620',
  ok: '#83D6BD',
  okTint: '#16382F',
  sky: '#060607', // el cielo detrás del globo: de noche
  skyCore: '#131316',
  brand: '#FFFFFF',
  edge: '#383838',
  shade: 'rgba(0, 0, 0, 0.5)',
  shadeSmall: 'rgba(0, 0, 0, 0)',
};

export type ThemeName = 'light' | 'dark';
export type PaletteColorName = keyof typeof light;
export type ColorName = PaletteColorName | 'white' | 'night';
export type ThemeColor = Exclude<ColorValue, null | number>;

export const isWeb = Platform.OS === 'web';
const isIOS = Platform.OS === 'ios';

/**
 * ¿Se puede cambiar de tema sin volver a abrir la aplicación? En la web cada color es una variable CSS y en el
 * iPhone un color dinámico del sistema: los estilos no cambian, cambia lo que significan. Android no tiene
 * nada parecido, así que allí el tema se decide al abrir.
 */
export const LIVE_THEME = isWeb || isIOS;

/** Los colores de cada tema, en hexadecimal. Solo para quien no entiende los de "colors": el mapa y el sistema. */
export const palettes: Record<ThemeName, Record<PaletteColorName, string>> = { light, dark };

const isTheme = (value: string | null): value is ThemeName => value === 'light' || value === 'dark';
const saved = readPref('tema');
/** Lo elegido en los ajustes: 'light', 'dark' o null, que es seguir al móvil o al navegador. */
let chosen: ThemeName | null = isTheme(saved) ? saved : null;
// Así también cambia lo que dibuja el sistema: el teclado, los avisos y la selección de texto.
if (!isWeb && chosen) Appearance.setColorScheme(chosen);

const systemTheme = (): ThemeName => (Appearance.getColorScheme() === 'dark' ? 'dark' : 'light');
const startedWith: ThemeName = chosen ?? systemTheme();
const currentTheme = (): ThemeName => (LIVE_THEME ? (chosen ?? systemTheme()) : startedWith);

const cssName = (name: PaletteColorName): string => `--g-${name}`;
function token(name: PaletteColorName): ThemeColor {
  if (isWeb) return `var(${cssName(name)})`;
  if (isIOS) return DynamicColorIOS({ light: light[name], dark: dark[name] }) as ThemeColor;
  return palettes[startedWith][name];
}

const paletteNames = Object.keys(light) as PaletteColorName[];

/** Los colores que usan las pantallas. No son texto en todas las plataformas: no los metas dentro de otra cadena. */
export const colors: Record<ColorName, ThemeColor> = {
  ...(Object.fromEntries(paletteNames.map((name) => [name, token(name)])) as Record<PaletteColorName, ThemeColor>),
  white: '#FFFFFF', // blanco de verdad, sobre fotos y sobre granate. Para fondos: "page" o "surface"
  night: '#060607', // detrás de las fotos a pantalla completa, siempre oscuro
};

const listeners = new Set<() => void>();
function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}
function changed(): void {
  if (isWeb) paintWeb(true);
  listeners.forEach((listener) => listener());
}
if (LIVE_THEME) Appearance.addChangeListener(changed);

const FADE = 300;

/** Guarda en memoria el tema elegido y lo aplica al momento. Solo si LIVE_THEME. */
export function applyTheme(theme: ThemeName | null): void {
  chosen = theme;
  if (!isWeb) Appearance.setColorScheme(theme ?? 'auto');
  changed();
}

/** El tema que se ve ahora: 'light' o 'dark'. */
export const useTheme = (): ThemeName => useSyncExternalStore(subscribe, currentTheme);
/** Lo elegido en los ajustes, que puede ser null (automático). */
export const useChosenTheme = (): ThemeName | null => useSyncExternalStore(subscribe, () => chosen);

/** Los colores para dibujos SVG. En el iPhone no se repintan solos al cambiar de tema: necesitan el color exacto. */
export function useSvgColors(): Record<PaletteColorName, ThemeColor> {
  const theme = useTheme();
  return isIOS ? palettes[theme] : colors;
}

/** Las variables CSS de los dos temas y la transición entre ellos. También lo usa la página del mapa. */
export const themeCss: string = (() => {
  const list = (palette: Record<PaletteColorName, string>) =>
    paletteNames.map((name) => `${cssName(name)}: ${palette[name]};`).join(' ');
  // Con @property el navegador sabe que son colores y puede pasar poco a poco de uno a otro. Sin eso, saltan.
  const typed = paletteNames.map(
    (name) => `@property ${cssName(name)} { syntax: '<color>'; inherits: true; initial-value: ${light[name]}; }`,
  );
  return `${typed.join('\n')}
:root { color-scheme: light; ${list(light)} }
:root[data-theme='dark'] { color-scheme: dark; ${list(dark)} }
:root.theme-fade { transition: ${paletteNames.map((name) => `${cssName(name)} ${FADE}ms ease`).join(', ')}; }
@media (prefers-reduced-motion: reduce) { :root.theme-fade { transition: none; } }`;
})();

let fading: ReturnType<typeof setTimeout> | undefined;
function paintWeb(fade: boolean): void {
  if (typeof document === 'undefined') return;
  const root = document.documentElement;
  if (fade) {
    root.classList.add('theme-fade');
    clearTimeout(fading);
    fading = setTimeout(() => root.classList.remove('theme-fade'), FADE + 50);
  }
  root.dataset.theme = currentTheme();
}
if (isWeb && typeof document !== 'undefined') {
  const sheet = document.createElement('style');
  sheet.textContent = themeCss;
  document.head.append(sheet);
  paintWeb(false);
}

/** Plus Jakarta Sans: redonda y clara, se lee bien en tarjetas pequeñas y en titulares. */
export const fonts = {
  body: 'PlusJakartaSans_400Regular',
  medium: 'PlusJakartaSans_500Medium',
  bold: 'PlusJakartaSans_600SemiBold',
  display: 'PlusJakartaSans_700Bold',
};

export const radius = { sm: 8, md: 12, lg: 18, full: 999 };

const layer = (
  offsetY: number,
  blurRadius: number,
  spreadDistance: number,
  color: ColorValue,
): BoxShadowValue => ({ offsetX: 0, offsetY, blurRadius, spreadDistance, color });
/** Un borde que no ocupa sitio, por fuera o, con "inset", por dentro. Va en "boxShadow: [ring(...)]". */
export const ring = (width: number, color: ColorValue, inset = false): BoxShadowValue => ({
  ...layer(0, 0, width, color),
  inset,
});

// Sobre negro una sombra no se ve: en oscuro la separación la da un borde fino, que en claro es transparente.
export const shadow: { boxShadow: BoxShadowValue[] } = {
  boxShadow: [ring(1, colors.edge), layer(6, 20, 0, colors.shade)],
};
export const shadowSmall: { boxShadow: BoxShadowValue[] } = {
  boxShadow: [ring(1, colors.edge), layer(2, 8, 0, colors.shadeSmall)],
};

export const MAX_WIDTH = 1240;

/** Dice si la pantalla es ancha. Las pantallas lo usan para colocar una columna o dos. */
export function useLayout() {
  const { width, height } = useWindowDimensions();
  return {
    width,
    height,
    wide: width >= 1000, // ordenador: dos columnas y menú arriba
    medium: width >= 640, // tableta
    gutter: width >= 640 ? 32 : 20, // margen lateral
  };
}
