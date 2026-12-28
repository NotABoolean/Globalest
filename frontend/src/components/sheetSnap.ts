export const SHEET_MODES = {
  COLLAPSED: 'collapsed',
  PEEK: 'peek',
  FULL: 'full',
} as const;

export type SheetMode = (typeof SHEET_MODES)[keyof typeof SHEET_MODES];

export const COLLAPSED_HEIGHT = 76;
// Lo que ocupan la cabecera y una fila de tarjetas. Si el contenido mide más, el panel crece con él.
export const PEEK_HEIGHT = 208;

const FLICK_VELOCITY = 0.45;

/** Mantiene la altura del panel dentro de los límites permitidos. */
export function clampSheetHeight(height: number, minHeight = COLLAPSED_HEIGHT, maxHeight = 640): number {
  return Math.max(minHeight, Math.min(maxHeight, height));
}

/**
 * Decide a qué posición se ancla el panel al soltar el dedo.
 * Un gesto rápido (flick) avanza o retrocede un paso; si se suelta despacio, va al anclaje más cercano.
 */
export function resolveNextSheetMode({
  currentMode,
  currentHeight,
  vy,
  minHeight = COLLAPSED_HEIGHT,
  peekHeight = PEEK_HEIGHT,
  maxHeight = 640,
}: {
  currentMode: SheetMode;
  currentHeight: number;
  vy: number;
  minHeight?: number;
  peekHeight?: number;
  maxHeight?: number;
}): SheetMode {
  if (vy < -FLICK_VELOCITY) {
    if (currentMode === SHEET_MODES.COLLAPSED) return SHEET_MODES.PEEK;
    return SHEET_MODES.FULL;
  }
  if (vy > FLICK_VELOCITY) {
    if (currentMode === SHEET_MODES.FULL) return SHEET_MODES.PEEK;
    return SHEET_MODES.COLLAPSED;
  }

  const anchors = [
    { mode: SHEET_MODES.COLLAPSED, height: minHeight },
    { mode: SHEET_MODES.PEEK, height: peekHeight },
    { mode: SHEET_MODES.FULL, height: maxHeight },
  ];
  let best = anchors[0];
  let bestDistance = Math.abs(currentHeight - best.height);
  for (let i = 1; i < anchors.length; i += 1) {
    const distance = Math.abs(currentHeight - anchors[i].height);
    if (distance < bestDistance) {
      best = anchors[i];
      bestDistance = distance;
    }
  }
  return best.mode;
}

/** A pantalla completa el panel ya no puede subir más: deslizar la cabecera hacia arriba pasa de tour. */
export function headerSwipeGoesNext(startHeight: number, maxHeight: number, dy: number): boolean {
  return startHeight >= maxHeight - 4 && dy < -24;
}

/** Por dónde va el panel, según lo que mide ahora mismo. Decide qué hay que tener dibujado. */
export type SheetStage = 'collapsed' | 'peek' | 'low' | 'high' | 'full';

/** Del recorrido entre la lista y la pantalla completa, en qué parte la foto sustituye a las tarjetas. */
export const FADE = { from: 0.02, to: 0.14 } as const;

/**
 * "low" y "high" son el camino entre la lista y la pantalla completa, antes y después de que la foto tape
 * a las tarjetas. Se llama en cada fotograma desde el hilo de la interfaz, por eso es un worklet.
 */
export function sheetStage(height: number, peekHeight: number, maxHeight: number): SheetStage {
  'worklet';
  if (height <= COLLAPSED_HEIGHT + 4) return 'collapsed';
  if (height <= peekHeight + 4) return 'peek';
  if (height >= maxHeight - 4) return 'full';
  return (height - peekHeight) / (maxHeight - peekHeight) < (FADE.from + FADE.to) / 2 ? 'low' : 'high';
}

export function targetHeightForMode(mode: SheetMode, maxHeight: number, peekHeight = PEEK_HEIGHT): number {
  if (mode === SHEET_MODES.COLLAPSED) return COLLAPSED_HEIGHT;
  if (mode === SHEET_MODES.FULL) return maxHeight;
  return peekHeight;
}
