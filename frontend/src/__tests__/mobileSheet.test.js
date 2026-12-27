import {
  clampSheetHeight,
  COLLAPSED_HEIGHT,
  FADE,
  headerSwipeGoesNext,
  PEEK_HEIGHT,
  resolveNextSheetMode,
  SHEET_MODES,
  sheetStage,
  targetHeightForMode,
} from '../components/sheetSnap';

describe('MobileTourSheet snap logic', () => {
  test('clampSheetHeight bounds values inside [min, max]', () => {
    expect(clampSheetHeight(10, COLLAPSED_HEIGHT, 700)).toBe(COLLAPSED_HEIGHT);
    expect(clampSheetHeight(900, COLLAPSED_HEIGHT, 700)).toBe(700);
    expect(clampSheetHeight(320, COLLAPSED_HEIGHT, 700)).toBe(320);
  });

  test('fast upward flick steps up one mode', () => {
    expect(
      resolveNextSheetMode({
        currentMode: SHEET_MODES.COLLAPSED,
        currentHeight: 110,
        vy: -0.9,
        maxHeight: 700,
      }),
    ).toBe(SHEET_MODES.PEEK);

    expect(
      resolveNextSheetMode({
        currentMode: SHEET_MODES.PEEK,
        currentHeight: 280,
        vy: -0.9,
        maxHeight: 700,
      }),
    ).toBe(SHEET_MODES.FULL);

    expect(
      resolveNextSheetMode({
        currentMode: SHEET_MODES.FULL,
        currentHeight: 680,
        vy: -0.9,
        maxHeight: 700,
      }),
    ).toBe(SHEET_MODES.FULL);
  });

  test('fast downward flick steps down one mode', () => {
    expect(
      resolveNextSheetMode({
        currentMode: SHEET_MODES.FULL,
        currentHeight: 620,
        vy: 0.9,
        maxHeight: 700,
      }),
    ).toBe(SHEET_MODES.PEEK);

    expect(
      resolveNextSheetMode({
        currentMode: SHEET_MODES.PEEK,
        currentHeight: 210,
        vy: 0.9,
        maxHeight: 700,
      }),
    ).toBe(SHEET_MODES.COLLAPSED);

    expect(
      resolveNextSheetMode({
        currentMode: SHEET_MODES.COLLAPSED,
        currentHeight: COLLAPSED_HEIGHT,
        vy: 0.9,
        maxHeight: 700,
      }),
    ).toBe(SHEET_MODES.COLLAPSED);
  });

  test('slow release snaps to the nearest anchor', () => {
    expect(
      resolveNextSheetMode({
        currentMode: SHEET_MODES.PEEK,
        currentHeight: 120,
        vy: 0.05,
        maxHeight: 700,
      }),
    ).toBe(SHEET_MODES.COLLAPSED);

    expect(
      resolveNextSheetMode({
        currentMode: SHEET_MODES.FULL,
        currentHeight: 310,
        vy: 0.1,
        maxHeight: 700,
      }),
    ).toBe(SHEET_MODES.PEEK);

    expect(
      resolveNextSheetMode({
        currentMode: SHEET_MODES.PEEK,
        currentHeight: 540,
        vy: -0.1,
        maxHeight: 700,
      }),
    ).toBe(SHEET_MODES.FULL);
  });

  test('la frontera de velocidad 0.45 solo cuenta como flick si se supera', () => {
    expect(
      resolveNextSheetMode({
        currentMode: SHEET_MODES.PEEK,
        currentHeight: 680,
        vy: 0.45,
        maxHeight: 700,
      }),
    ).toBe(SHEET_MODES.FULL);

    expect(
      resolveNextSheetMode({
        currentMode: SHEET_MODES.PEEK,
        currentHeight: 680,
        vy: 0.46,
        maxHeight: 700,
      }),
    ).toBe(SHEET_MODES.COLLAPSED);

    expect(
      resolveNextSheetMode({
        currentMode: SHEET_MODES.PEEK,
        currentHeight: COLLAPSED_HEIGHT,
        vy: -0.45,
        maxHeight: 700,
      }),
    ).toBe(SHEET_MODES.COLLAPSED);

    expect(
      resolveNextSheetMode({
        currentMode: SHEET_MODES.PEEK,
        currentHeight: COLLAPSED_HEIGHT,
        vy: -0.46,
        maxHeight: 700,
      }),
    ).toBe(SHEET_MODES.FULL);
  });

  test('sheetStage respeta las fronteras exactas de las 5 etapas, también si el muelle se pasa', () => {
    const peek = 208;
    const max = 700;
    const at = (height) => sheetStage(height, peek, max);
    const midpoint = peek + ((FADE.from + FADE.to) / 2) * (max - peek);

    expect(at(COLLAPSED_HEIGHT + 4)).toBe('collapsed');
    expect(at(COLLAPSED_HEIGHT + 5)).toBe('peek');
    expect(at(peek + 4)).toBe('peek');
    expect(at(peek + 5)).toBe('low');
    expect(at(midpoint - 0.1)).toBe('low');
    expect(at(midpoint)).toBe('high');
    expect(at(max - 5)).toBe('high');
    expect(at(max - 4)).toBe('full');
    expect(at(max + 6)).toBe('full');
  });

  test('deslizar la cabecera hacia arriba solo pasa de tour a pantalla completa', () => {
    expect(headerSwipeGoesNext(700, 700, -60)).toBe(true);
    expect(headerSwipeGoesNext(700, 700, 60)).toBe(false); // hacia abajo cierra el panel
    expect(headerSwipeGoesNext(700, 700, -10)).toBe(false); // un roce no cuenta
    expect(headerSwipeGoesNext(208, 700, -60)).toBe(false); // desde la lista, sube el panel
  });

  test('targetHeightForMode devuelve la altura de cada modo y respeta peekHeight', () => {
    expect(targetHeightForMode(SHEET_MODES.COLLAPSED, 700)).toBe(COLLAPSED_HEIGHT);
    expect(targetHeightForMode(SHEET_MODES.PEEK, 700)).toBe(PEEK_HEIGHT);
    expect(targetHeightForMode(SHEET_MODES.PEEK, 700, 260)).toBe(260);
    expect(targetHeightForMode(SHEET_MODES.FULL, 700)).toBe(700);
  });
});
