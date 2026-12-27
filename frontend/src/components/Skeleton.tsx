import type { StyleProp, ViewStyle } from 'react-native';
import Animated, { useReducedMotion } from 'react-native-reanimated';
import { colors, radius } from '../theme';

const pulse = {
  animationName: { from: { opacity: 1 }, to: { opacity: 0.45 } },
  animationDuration: '800ms',
  animationIterationCount: 'infinite',
  animationDirection: 'alternate',
} as const;

/** Bloque gris que late: ocupa el sitio de algo que todavía se está descargando. */
export function Skeleton({ style }: { style?: StyleProp<ViewStyle> }) {
  const reducedMotion = useReducedMotion();
  return (
    <Animated.View
      style={[{ backgroundColor: colors.mist, borderRadius: radius.sm }, !reducedMotion && pulse, style]}
    />
  );
}
