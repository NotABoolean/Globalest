export const SHEET_MODES = {
  COLLAPSED: 'collapsed',
  PEEK: 'peek',
  FULL: 'full',
};

export const COLLAPSED_HEIGHT = 76;
// Lo que ocupan la cabecera y una fila de tarjetas. Si el contenido mide más, el panel crece con él.
export const PEEK_HEIGHT = 208;

const FLICK_VELOCITY = 0.45;

/** Mantiene la altura del panel dentro de los límites permitidos. */
export function clampSheetHeight(height, minHeight = COLLAPSED_HEIGHT, maxHeight = 640) {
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
}) {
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

export function targetHeightForMode(mode, maxHeight, peekHeight = PEEK_HEIGHT) {
  if (mode === SHEET_MODES.COLLAPSED) return COLLAPSED_HEIGHT;
  if (mode === SHEET_MODES.FULL) return maxHeight;
  return peekHeight;
}
