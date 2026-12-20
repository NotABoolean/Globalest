import { Platform, useWindowDimensions } from 'react-native';

/**
 * El aspecto de toda la aplicación en un solo sitio. Si quieres cambiar un color o un tamaño,
 * cámbialo aquí y se actualiza en todas las pantallas.
 */
export const colors = {
  ink: '#222222', // textos
  soft: '#6A6A6A', // textos secundarios
  line: '#DDDDDD', // bordes
  mist: '#F7F7F7', // fondos suaves: la franja del buscador
  white: '#FFFFFF',
  primary: '#222222', // botones principales y lo seleccionado: casi negro, para que mande la foto
  primaryDark: '#000000',
  tint: '#F2F2F2', // fondo de iconos, huecos sin foto y estados al pasar el ratón
  route: '#D93B1F', // color de marca: el logo, la ruta, las paradas y el botón de buscar
  routeDark: '#B42E16', // el mismo coral, legible como texto pequeño sobre blanco
  star: '#E5A100',
  danger: '#B3261E',
  dangerTint: '#FCEBE9',
  ok: '#1B7A4B',
  okTint: '#E5F4EB',
};

/** Plus Jakarta Sans: redonda y clara, se lee bien en tarjetas pequeñas y en titulares. */
export const fonts = {
  body: 'PlusJakartaSans_400Regular',
  medium: 'PlusJakartaSans_500Medium',
  bold: 'PlusJakartaSans_600SemiBold',
  display: 'PlusJakartaSans_700Bold',
  black: 'PlusJakartaSans_800ExtraBold', // solo para el logo
};

export const radius = { sm: 8, md: 12, lg: 18, full: 999 };

export const shadow = { boxShadow: '0 6px 20px rgba(0, 0, 0, 0.12)' };
export const shadowSmall = { boxShadow: '0 2px 8px rgba(0, 0, 0, 0.12)' };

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

export const isWeb = Platform.OS === 'web';
