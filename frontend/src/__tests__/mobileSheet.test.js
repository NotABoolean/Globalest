import {
  clampSheetHeight,
  COLLAPSED_HEIGHT,
  resolveNextSheetMode,
  SHEET_MODES,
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
});
