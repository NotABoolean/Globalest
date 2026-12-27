import { createInitialDemoState } from '../demo/demoData';
import { safeId } from '../safeId';

describe('safeId', () => {
  test('acepta los UUID del backend y todos los tours y salidas de la demo', () => {
    const { tours, occurrencesByTour } = createInitialDemoState();
    const ids = [
      '0198c1f2-7a3b-7c4d-8e5f-0123456789ab',
      ...tours.map((tour) => tour.id),
      ...Object.values(occurrencesByTour).flat().map((occurrence) => occurrence.id),
    ];
    expect(ids.filter((id) => safeId(id) !== id)).toEqual([]);
  });

  test('si el parámetro viene repetido, usa el primero', () => {
    expect(safeId(['demo-bcn-gotic', 'otro-tour'])).toBe('demo-bcn-gotic');
  });

  test.each([
    undefined, [], '', 'corto', 'a'.repeat(65),
    '../../reservas', 'tours/123456', '//evil.example', 'https:evil', 'javascript:alert', '..%2f..%2fadmin', 'demo tour 1', 'demo-tour?x=1', 'demo-tour\n',
  ])('rechaza %j', (param) => {
    expect(safeId(param)).toBeNull();
  });
});
