import React, { act } from 'react';
import { router } from 'expo-router';
import { createRoot } from 'test-renderer';
import { withdrawTour } from '../api';
import { lang, setLanguage } from '../i18n';
import { toStopsPayload } from '../publish/RouteEditor';
import DeleteTour from '../tour/DeleteTour';
import { invalidateTour, toursChanged } from '../tourCache';

const mockToast = jest.fn();

jest.mock('react-native-reanimated', () => {
  const { View } = require('react-native');
  const anim = { duration: () => ({}) };
  return {
    __esModule: true,
    default: { View },
    FadeIn: anim,
    FadeOut: anim,
    LinearTransition: anim,
  };
});
jest.mock('@expo/vector-icons/Feather', () => () => null);
jest.mock('../map/MapView', () => ({ __esModule: true, default: () => null }));
jest.mock('../api', () => ({ withdrawTour: jest.fn(async () => null), findPlace: jest.fn() }));
jest.mock('../toast', () => ({ useToast: () => mockToast }));
jest.mock('../tourCache', () => ({ invalidateTour: jest.fn(), toursChanged: jest.fn() }));
jest.mock('expo-router', () => ({ router: { dismissTo: jest.fn() } }));

let prevActEnv;
let prevLang;
let roots;

beforeEach(() => {
  prevActEnv = globalThis.IS_REACT_ACT_ENVIRONMENT;
  globalThis.IS_REACT_ACT_ENVIRONMENT = true;
  prevLang = lang;
  setLanguage('es');
  jest.clearAllMocks();
  roots = [];
});

afterEach(() => {
  for (const root of roots) {
    act(() => {
      root.unmount();
    });
  }
  jest.restoreAllMocks();
  setLanguage(prevLang);
  globalThis.IS_REACT_ACT_ENVIRONMENT = prevActEnv;
});

function render(element) {
  const root = createRoot();
  roots.push(root);
  act(() => {
    root.render(element);
  });
  return root.container;
}

function collectText(node) {
  if (typeof node === 'string') return node;
  return node.children.map(collectText).join('');
}

function findButton(container, label) {
  return container.queryAll((n) => n.props.role === 'button' && n.props.accessibilityLabel === label)[0];
}

function press(node) {
  const event = {
    nativeEvent: {
      identifier: 1,
      locationX: 0,
      locationY: 0,
      pageX: 0,
      pageY: 0,
      timestamp: Date.now(),
      touches: [],
      changedTouches: [],
    },
    currentTarget: { measure: () => {} },
    timeStamp: Date.now(),
    persist: () => {},
    preventDefault: () => {},
    stopPropagation: () => {},
  };
  act(() => {
    if (node.props.onStartShouldSetResponder && !node.props.onStartShouldSetResponder(event)) return;
    node.props.onResponderGrant?.(event);
    node.props.onResponderRelease?.(event);
  });
}

describe('RouteEditor.toStopsPayload', () => {
  test('recorta textos, rellena nombres vacíos, convierte descripciones vacías a null y quita id', () => {
    const payload = toStopsPayload([
      { id: 10, name: '   ', description: '  Mirador  ', latitude: 40.41, longitude: -3.70 },
      { id: 11, name: '', description: '   ', latitude: 40.42, longitude: -3.71 },
      { id: 12, name: '  Plaza Mayor ', description: '', latitude: 40.43, longitude: -3.72 },
    ]);

    expect(payload).toEqual([
      { name: 'Parada 1', description: 'Mirador', latitude: 40.41, longitude: -3.70 },
      { name: 'Parada 2', description: null, latitude: 40.42, longitude: -3.71 },
      { name: 'Plaza Mayor', description: null, latitude: 40.43, longitude: -3.72 },
    ]);
    for (const stop of payload) expect('id' in stop).toBe(false);
  });
});

describe('DeleteTour', () => {
  test('suma solo plazas reservadas futuras, avisa sin dates y al confirmar borra y navega', async () => {
    jest.spyOn(Date, 'now').mockReturnValue(Date.parse('2027-06-01T08:00:00Z'));

    const withDates = render(
      React.createElement(DeleteTour, {
        tour: { id: 'tour-42' },
        dates: [
          { startsAt: '2027-05-30T08:00:00Z', capacity: 10, availableSeats: 2 }, // pasada: 8 no cuentan
          { startsAt: '2027-06-12T08:00:00Z', capacity: 10, availableSeats: 7 }, // 3
          { startsAt: '2027-06-13T08:00:00Z', capacity: 5, availableSeats: 4 },  // 1
        ],
      }),
    );
    press(findButton(withDates, 'Eliminar tour'));
    expect(collectText(withDates)).toContain('Plazas reservadas que se cancelarán: 4.');

    const withoutDates = render(
      React.createElement(DeleteTour, { tour: { id: 'tour-42' }, dates: null }),
    );
    press(findButton(withoutDates, 'Eliminar tour'));
    expect(collectText(withoutDates)).toContain('Si tiene reservas próximas, se cancelarán.');

    await act(async () => {
      const btn = findButton(withDates, 'Sí, eliminar');
      const event = {
        nativeEvent: { identifier: 1, locationX: 0, locationY: 0, pageX: 0, pageY: 0, timestamp: Date.now(), touches: [], changedTouches: [] },
        currentTarget: { measure: () => {} },
        timeStamp: Date.now(),
        persist: () => {},
        preventDefault: () => {},
        stopPropagation: () => {},
      };
      btn.props.onResponderGrant?.(event);
      btn.props.onResponderRelease?.(event);
    });

    expect(withdrawTour).toHaveBeenCalledWith('tour-42', undefined);
    expect(invalidateTour).toHaveBeenCalledWith('tour-42');
    expect(toursChanged).toHaveBeenCalledTimes(1);
    expect(router.dismissTo).toHaveBeenCalledWith('/cuenta');
  });

  test('si alguien reserva mientras tanto, vuelve a pedir las fechas', async () => {
    jest.spyOn(Date, 'now').mockReturnValue(Date.parse('2027-06-01T08:00:00Z'));
    withdrawTour.mockRejectedValueOnce(Object.assign(new Error('No'), { status: 409, code: 'FORCE_MAJEURE_REQUIRED' }));
    const onStale = jest.fn();
    const screen = render(React.createElement(DeleteTour, { tour: { id: 'tour-42' }, dates: [], onStale }));
    press(findButton(screen, 'Eliminar tour'));
    await act(async () => press(findButton(screen, 'Sí, eliminar')));
    expect(onStale).toHaveBeenCalledTimes(1);
    expect(collectText(screen)).toContain('Solo se puede cancelar por causa mayor');
  });

  test('con reservas esta semana pide causa mayor antes de dejar seguir', async () => {
    jest.spyOn(Date, 'now').mockReturnValue(Date.parse('2027-06-01T08:00:00Z'));
    const screen = render(
      React.createElement(DeleteTour, {
        tour: { id: 'tour-42' },
        dates: [{ startsAt: '2027-06-03T08:00:00Z', capacity: 10, availableSeats: 7 }],
      }),
    );
    press(findButton(screen, 'Eliminar tour'));
    expect(collectText(screen)).toContain('Solo se puede cancelar por causa mayor');
    await act(async () => press(findButton(screen, 'Sí, eliminar')));
    expect(withdrawTour).not.toHaveBeenCalled();

    press(findButton(screen, 'Mal tiempo'));
    await act(async () => press(findButton(screen, 'Sí, eliminar')));
    expect(withdrawTour).toHaveBeenCalledWith('tour-42', { category: 'WEATHER' });
  });
});
