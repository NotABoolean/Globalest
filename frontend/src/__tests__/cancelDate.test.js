import React, { act } from 'react';
import { createRoot } from 'test-renderer';
import { cancelOccurrence } from '../api';
import { lang, setLanguage } from '../i18n';
import CancelDate from '../tour/CancelDate';

const mockToast = jest.fn();
jest.mock('react-native-reanimated', () => {
  const { View } = require('react-native');
  const anim = { duration: () => ({}) };
  return { __esModule: true, default: { View }, FadeInDown: anim, LinearTransition: anim };
});
jest.mock('@expo/vector-icons/Feather', () => () => null);
jest.mock('../api', () => ({ cancelOccurrence: jest.fn(async () => null) }));
jest.mock('../toast', () => ({ useToast: () => mockToast }));

const NOW = Date.parse('2027-06-01T08:00:00Z');
const date = (startsAt, availableSeats) => ({
  id: 'd1', tourId: 'tour-42', date: startsAt.slice(0, 10), startTime: '10:00:00', endTime: '12:00:00',
  capacity: 10, availableSeats, timeZone: 'Europe/Madrid', startsAt,
});
const FAR = date('2027-07-01T08:00:00Z', 7);
const NEAR = date('2027-06-04T08:00:00Z', 7);

let previousLang, previousEnv, root, onCancelled;
beforeEach(() => {
  previousEnv = globalThis.IS_REACT_ACT_ENVIRONMENT;
  globalThis.IS_REACT_ACT_ENVIRONMENT = true;
  previousLang = lang;
  setLanguage('es');
  jest.clearAllMocks();
  jest.spyOn(Date, 'now').mockReturnValue(NOW);
  onCancelled = jest.fn();
});
afterEach(() => {
  act(() => root.unmount());
  jest.restoreAllMocks();
  setLanguage(previousLang);
  globalThis.IS_REACT_ACT_ENVIRONMENT = previousEnv;
});

function show(departure) {
  root = createRoot();
  act(() => {
    root.render(React.createElement(CancelDate, { tourId: 'tour-42', date: departure, onCancelled, onStale: jest.fn(), onClose: jest.fn() }));
  });
  return root.container;
}
const text = (node) => (typeof node === 'string' ? node : node.children.map(text).join(''));
const button = (label) => root.container.queryAll((n) => n.props.role === 'button' && n.props.accessibilityLabel === label)[0];
const field = () => root.container.queryAll((n) => n.type === 'TextInput')[0];

async function press(label) {
  const node = button(label);
  const event = {
    nativeEvent: { identifier: 1, locationX: 0, locationY: 0, pageX: 0, pageY: 0, timestamp: 0, touches: [], changedTouches: [] },
    currentTarget: { measure: () => {} }, timeStamp: 0, persist: () => {}, preventDefault: () => {}, stopPropagation: () => {},
  };
  await act(async () => {
    if (node.props.onStartShouldSetResponder && !node.props.onStartShouldSetResponder(event)) return;
    node.props.onResponderGrant?.(event);
    node.props.onResponderRelease?.(event);
  });
}
const write = (value) => act(async () => field().props.onChangeText(value));

test('con tiempo de sobra no pide motivo, pero dice cuántas plazas se cancelan', async () => {
  const container = show(FAR);
  expect(text(container)).toContain('Plazas reservadas que se cancelarán: 3.');
  expect(text(container)).not.toContain('causa mayor');

  await press('Sí, cancelar la salida');

  expect(cancelOccurrence).toHaveBeenCalledWith('tour-42', 'd1', undefined);
  expect(onCancelled).toHaveBeenCalledTimes(1);
});

test('con menos de 7 días no deja seguir sin motivo', async () => {
  show(NEAR);
  await press('Sí, cancelar la salida');
  expect(cancelOccurrence).not.toHaveBeenCalled();

  await press('Mal tiempo');
  await press('Sí, cancelar la salida');
  expect(cancelOccurrence).toHaveBeenCalledWith('tour-42', 'd1', { category: 'WEATHER' });
});

test('«Otro motivo» obliga a explicarlo', async () => {
  show(NEAR);
  await press('Otro motivo');
  await press('Sí, cancelar la salida');
  await write('   ');
  await press('Sí, cancelar la salida');
  expect(cancelOccurrence).not.toHaveBeenCalled();

  await write(' obras en la plaza ');
  await press('Sí, cancelar la salida');
  expect(cancelOccurrence).toHaveBeenCalledWith('tour-42', 'd1', { category: 'OTHER', note: 'obras en la plaza' });
});

test('si alguien reserva mientras tanto, pide el motivo sin cerrarse', async () => {
  const container = show({ ...NEAR, availableSeats: 10 });
  expect(text(container)).not.toContain('causa mayor');
  cancelOccurrence.mockRejectedValueOnce(Object.assign(new Error('No'), { code: 'FORCE_MAJEURE_REQUIRED', status: 409 }));

  await press('Sí, cancelar la salida');

  expect(text(container)).toContain('Solo se puede cancelar por causa mayor');
  expect(onCancelled).not.toHaveBeenCalled();
});

test('si falla la conexión, lo escrito sigue ahí', async () => {
  show(NEAR);
  await press('Otro motivo');
  await write('obras');
  cancelOccurrence.mockRejectedValueOnce(Object.assign(new Error('Sin conexión'), { code: 'NETWORK' }));

  await press('Sí, cancelar la salida');

  expect(mockToast).toHaveBeenCalledWith(expect.any(Error));
  expect(field().props.value).toBe('obras');
  await press('Sí, cancelar la salida');
  expect(onCancelled).toHaveBeenCalledTimes(1);
});
