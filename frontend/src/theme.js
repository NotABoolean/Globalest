import { Appearance, Platform, useWindowDimensions } from 'react-native';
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
};

// En oscuro lo que está más cerca es más claro: página, tarjeta y botón. El granate sube de tono, porque
// el de siempre no se distingue sobre negro.
const dark = {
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
};

export const isWeb = Platform.OS === 'web';

/** Lo elegido en los ajustes: 'light', 'dark' o null, que es seguir al móvil o al navegador. */
export const chosenTheme = ['light', 'dark'].find((t) => t === readPref('tema')) ?? null;
// Así también cambia lo que dibuja el sistema: el teclado, los avisos y la selección de texto.
if (!isWeb && chosenTheme) Appearance.setColorScheme(chosenTheme);

/**
 * Claro u oscuro. Se mira una vez, al abrir: los estilos de cada pantalla se crean entonces. Cambiarlo en los
 * ajustes vuelve a abrir la aplicación.
 */
export const isDark = (chosenTheme ?? Appearance.getColorScheme()) === 'dark';

export const colors = {
  ...(isDark ? dark : light),
  white: '#FFFFFF', // blanco de verdad, sobre fotos y sobre granate. Para fondos: "page" o "surface"
  sky: '#060607', // el cielo detrás del globo: es de noche en los dos modos
};

/** Plus Jakarta Sans: redonda y clara, se lee bien en tarjetas pequeñas y en titulares. */
export const fonts = {
  body: 'PlusJakartaSans_400Regular',
  medium: 'PlusJakartaSans_500Medium',
  bold: 'PlusJakartaSans_600SemiBold',
  display: 'PlusJakartaSans_700Bold',
};

export const radius = { sm: 8, md: 12, lg: 18, full: 999 };

// Sobre negro una sombra no se ve: en oscuro la separación la da un borde fino.
export const shadow = {
  boxShadow: isDark ? '0 0 0 1px #383838, 0 6px 20px rgba(0, 0, 0, 0.5)' : '0 6px 20px rgba(0, 0, 0, 0.12)',
};
export const shadowSmall = {
  boxShadow: isDark ? '0 0 0 1px #383838' : '0 2px 8px rgba(0, 0, 0, 0.12)',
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

// Así el navegador también pinta en oscuro lo suyo: barras de desplazamiento y campos.
if (isWeb && typeof document !== 'undefined') document.documentElement.style.colorScheme = isDark ? 'dark' : 'light';
