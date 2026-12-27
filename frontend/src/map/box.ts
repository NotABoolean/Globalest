/** Un recuadro del mapa: [latMin, lonMin, latMax, lonMax]. */
export type BoundingBox = [number, number, number, number];

export const WORLD: BoundingBox = [-90, -180, 90, 180];

export const inBox = (
  tour: { latitude: number | string; longitude: number | string },
  [south, west, north, east]: BoundingBox,
): boolean => {
  const lat = Number(tour.latitude);
  const lon = Number(tour.longitude);
  return lat >= south && lat <= north && lon >= west && lon <= east;
};

/** Un poco más grande por cada lado: así, mover el mapa unos píxeles no obliga a pedir nada. */
export function widen([south, west, north, east]: BoundingBox, share = 0.25): BoundingBox {
  const lat = (north - south) * share;
  const lon = (east - west) * share;
  return [
    Math.max(-90, south - lat),
    Math.max(-180, west - lon),
    Math.min(90, north + lat),
    Math.min(180, east + lon),
  ];
}

const contains = (big: BoundingBox, small: BoundingBox): boolean =>
  big[0] <= small[0] && big[1] <= small[1] && big[2] >= small[2] && big[3] >= small[3];

/**
 * ¿Sirve para "box" lo que ya se descargó? Sí, si la zona estaba dentro y llegaron todos sus tours. Si el
 * backend se dejó alguno, solo sirve para el mismo recuadro: al acercarse hay que preguntar otra vez.
 */
export function covers(
  loaded: { asked: BoundingBox; box: BoundingBox; tours: readonly unknown[]; total: number } | null | undefined,
  box: BoundingBox,
): boolean {
  if (!loaded) return false;
  if (loaded.asked.every((n, i) => n === box[i])) return true;
  return loaded.tours.length === loaded.total && contains(loaded.box, box);
}

/** El recuadro de un lugar encontrado por su nombre, como dos esquinas para la cámara. */
export function placeCorners({
  lat,
  lon,
  radiusMeters,
}: {
  lat: number;
  lon: number;
  radiusMeters: number;
}): [[number, number], [number, number]] {
  const dLat = radiusMeters / 111320;
  const dLon = dLat / Math.max(0.1, Math.cos((lat * Math.PI) / 180));
  return [[lat - dLat, lon - dLon], [lat + dLat, lon + dLon]];
}
