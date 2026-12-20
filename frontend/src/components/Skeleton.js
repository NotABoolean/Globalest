import { View } from 'react-native';
import Animated from 'react-native-reanimated';
import { colors, radius } from '../theme';

const pulse = {
  animationName: { from: { opacity: 1 }, to: { opacity: 0.45 } },
  animationDuration: '800ms',
  animationIterationCount: 'infinite',
  animationDirection: 'alternate',
};

/** Bloque gris que late: ocupa el sitio de algo que todavía se está descargando. */
export function Skeleton({ style }) {
  return (
    <Animated.View
      style={[{ backgroundColor: colors.mist, borderRadius: radius.sm }, pulse, style]}
    />
  );
}

export function CardSkeleton() {
  return (
    <View style={{ gap: 10 }} aria-hidden>
      <Skeleton style={{ aspectRatio: 4 / 3, borderRadius: radius.lg }} />
      <Skeleton style={{ height: 20, width: '80%' }} />
      <Skeleton style={{ height: 16, width: '50%' }} />
    </View>
  );
}
