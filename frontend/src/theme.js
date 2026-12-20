import { Platform, useWindowDimensions } from 'react-native';

/**
 * El aspecto de toda la aplicación en un solo sitio. Si quieres cambiar un color o un tamaño,
 * cámbialo aquí y se actualiza en todas las pantallas.
 */
export const colors = {
  ink: '#0E2A33', // textos
  soft: '#55707A', // textos secundarios
  line: '#DCE5E7', // bordes
  mist: '#F0F5F5', // fondos suaves
  white: '#FFFFFF',
  sea: '#0B4F5E', // color de marca: cabecera y botones
  seaDark: '#083C48',
  seaTint: '#DDECEE',
  route: '#FF6A3D', // reservado para la ruta: la línea, las paradas y el progreso
  routeDark: '#B93A12', // el mismo naranja, legible como texto sobre blanco
  star: '#E5A100',
  danger: '#B3261E',
  dangerTint: '#FCEBE9',
  ok: '#1B7A4B',
  okTint: '#E5F4EB',
};

/** Barlow nació de los carteles de carretera: encaja con una web de rutas y se lee bien en pequeño. */
export const fonts = {
  body: 'Barlow_400Regular',
  medium: 'Barlow_500Medium',
  bold: 'Barlow_600SemiBold',
  display: 'BarlowSemiCondensed_700Bold',
};

export const radius = { sm: 8, md: 12, lg: 20, full: 999 };

export const shadow = { boxShadow: '0 6px 24px rgba(8, 60, 72, 0.12)' };
export const shadowSmall = { boxShadow: '0 2px 8px rgba(8, 60, 72, 0.14)' };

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
