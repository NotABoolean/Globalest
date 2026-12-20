import { Text, View } from 'react-native';
import Svg, { Circle, Path } from 'react-native-svg';
import { colors, fonts } from '../theme';

/** El nombre con su símbolo: una G que es una ruta con salida y llegada. */
export default function Logo({ color = colors.ink, size = 26 }) {
  return (
    <View style={{ flexDirection: 'row', alignItems: 'center', gap: 9 }}>
      <Svg width={size} height={size} viewBox="0 0 28 28" aria-hidden>
        <Path
          d="M22.5 7.2A11 11 0 1 0 25 14H15.5"
          stroke={colors.route}
          strokeWidth={4}
          fill="none"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
        <Circle cx={15} cy={14} r={3.6} fill={color} />
      </Svg>
      <Text
        style={{
          fontFamily: fonts.display,
          fontSize: size * 0.96,
          lineHeight: size * 1.2,
          color,
          letterSpacing: -0.2,
        }}
      >
        Globalest
      </Text>
    </View>
  );
}
