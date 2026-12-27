import { useEffect, useMemo } from 'react';
import Animated, { Easing, ReduceMotion, useAnimatedProps, useSharedValue, withTiming } from 'react-native-reanimated';
import Svg, { Circle, Path } from 'react-native-svg';
import { useSvgColors, type ThemeColor } from '../theme';

const AnimatedPath = Animated.createAnimatedComponent(Path);
const STEPS = 14; // puntos intermedios entre dos paradas: a más puntos, curva más suave

/**
 * Dibuja la forma de una ruta con una línea que se traza sola. Es la firma visual de Globalest: en
 * cada tarjeta, el dibujo sale de las paradas reales del tour.
 *
 * "points" son pares [x, y] en cualquier unidad: se ajustan solos al tamaño pedido. Al cambiar
 * "playKey" la línea se vuelve a trazar.
 */
export default function RouteSketch({
  points,
  width,
  height,
  padding = 14,
  strokeWidth = 4,
  dot = 5,
  duration = 900,
  delay = 0,
  playKey,
  dotFill,
  color,
}: {
  points: readonly [number, number][];
  width: number;
  height: number;
  padding?: number;
  strokeWidth?: number;
  dot?: number;
  duration?: number;
  delay?: number;
  playKey?: number;
  dotFill?: ThemeColor;
  color?: ThemeColor;
}) {
  const svg = useSvgColors();
  const line = color ?? svg.route;
  const { path, length, nodes } = useMemo(
    () => buildPath(points, width, height, padding),
    [points, width, height, padding],
  );
  const progress = useSharedValue(0);

  useEffect(() => {
    progress.value = 0;
    const timer = setTimeout(() => {
      progress.value = withTiming(1, {
        duration,
        easing: Easing.inOut(Easing.cubic),
        reduceMotion: ReduceMotion.System,
      });
    }, delay);
    return () => clearTimeout(timer);
  }, [progress, duration, delay, playKey, path]);

  // La línea es un guion tan largo como la ruta que se va deslizando hasta verse entero.
  const animatedProps = useAnimatedProps(() => ({ strokeDashoffset: length * (1 - progress.value) }));

  return (
    <Svg width={width} height={height} viewBox={`0 0 ${width} ${height}`} aria-hidden>
      <Path d={path} stroke={line} strokeOpacity={0.25} strokeWidth={strokeWidth} fill="none" strokeLinecap="round" />
      <AnimatedPath
        d={path}
        stroke={line}
        strokeWidth={strokeWidth}
        fill="none"
        strokeLinecap="round"
        strokeLinejoin="round"
        strokeDasharray={[length, length]}
        animatedProps={animatedProps}
      />
      {nodes.map(([x, y], i) => (
        <Circle
          key={i}
          cx={x}
          cy={y}
          r={dot}
          fill={i === nodes.length - 1 ? line : dotFill ?? svg.surface}
          stroke={line}
          strokeWidth={strokeWidth * 0.75}
        />
      ))}
    </Svg>
  );
}

/** Convierte las paradas de un tour en puntos dibujables: x = longitud, y = latitud al revés. */
export function sketchPoints(stops: readonly { latitude: number | string; longitude: number | string }[]): [number, number][] {
  return stops.map((s): [number, number] => {
    const lat = Number(s.latitude);
    // Lejos del ecuador, un grado de longitud mide menos que uno de latitud: esto lo corrige.
    return [Number(s.longitude) * Math.cos((lat * Math.PI) / 180), -lat];
  });
}

/** Encaja los puntos en el recuadro, los une con una curva y mide su longitud. */
function buildPath(points: readonly [number, number][], width: number, height: number, padding: number) {
  const xs = points.map(([x]) => x);
  const ys = points.map(([, y]) => y);
  const minX = Math.min(...xs);
  const minY = Math.min(...ys);
  const spanX = Math.max(...xs) - minX;
  const spanY = Math.max(...ys) - minY;
  const scale = Math.min(
    (width - padding * 2) / (spanX || 1e-9),
    (height - padding * 2) / (spanY || 1e-9),
  );
  const fits = spanX > 0 || spanY > 0;
  const nodes: [number, number][] = points.map(([x, y]) => [
    width / 2 + (fits ? (x - minX - spanX / 2) * scale : 0),
    height / 2 + (fits ? (y - minY - spanY / 2) * scale : 0),
  ]);

  // Catmull-Rom: una curva que pasa por todos los puntos sin esquinas.
  const curve: [number, number][] = [nodes[0]];
  for (let i = 0; i < nodes.length - 1; i++) {
    const [a, b, c, d] = [nodes[i - 1] ?? nodes[i], nodes[i], nodes[i + 1], nodes[i + 2] ?? nodes[i + 1]];
    for (let step = 1; step <= STEPS; step++) {
      const t = step / STEPS;
      const coord = (k: 0 | 1) =>
        0.5 *
        (2 * b[k] +
          (c[k] - a[k]) * t +
          (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * t * t +
          (3 * b[k] - a[k] - 3 * c[k] + d[k]) * t * t * t);
      curve.push([coord(0), coord(1)]);
    }
  }
  let length = 0;
  for (let i = 1; i < curve.length; i++) {
    length += Math.hypot(curve[i][0] - curve[i - 1][0], curve[i][1] - curve[i - 1][1]);
  }
  const path = curve.map(([x, y], i) => `${i ? 'L' : 'M'}${x.toFixed(1)} ${y.toFixed(1)}`).join('');
  return { path, length: Math.max(1, length), nodes };
}
