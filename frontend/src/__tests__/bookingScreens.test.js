import React, { act } from 'react';
import { createRoot } from 'test-renderer';
import { cancelBooking, cancelOccurrence, getMyBookings, getOccurrences } from '../api';
import Bookings from '../app/(tabs)/reservas';
import { lang, setLanguage } from '../i18n';
import Dates from '../tour/Dates';

// Las dos pantallas donde se cancela, montadas enteras: la ficha de quien organiza y «Mis reservas».

const mockToast = jest.fn();
const mockUser = { id: 'u1' };
jest.mock('react-native-reanimated', () => {
  const { View } = require('react-native');
  const anim = { duration: () => anim, delay: () => anim };
  return { __esModule: true, default: { View }, FadeInDown: anim, LinearTransition: anim };
});
jest.mock('@expo/vector-icons/Feather', () => () => null);
jest.mock('expo-router', () => ({
  router: { navigate: jest.fn() },
  useFocusEffect: (effect) => require('react').useEffect(effect, [effect]),
}));
jest.mock('../api', () => ({
  addOccurrence: jest.fn(), cancelBooking: jest.fn(), cancelOccurrence: jest.fn(async () => null),
  getMyBookings: jest.fn(), getOccurrences: jest.fn(), getTourQuietly: jest.fn(async () => { throw new Error('sin ficha'); }),
}));
jest.mock('../toast', () => ({ useToast: () => mockToast }));
jest.mock('../session', () => ({ useSession: () => ({ user: mockUser, ready: true }) }));
jest.mock('../seo/SeoHead', () => () => null);
jest.mock('../components/Page', () => ({ children }) => children);
jest.mock('../components/Skeleton', () => ({ Skeleton: () => null }));
jest.mock('../components/TourCard', () => ({ openTour: jest.fn(), TourCover: () => null }));

const NOW = Date.parse('2027-06-01T08:00:00Z');
const departure = (more) => ({
  id: 'd1', tourId: 't1', date: '2027-06-04', startTime: '10:00:00', endTime: '12:00:00', capacity: 10,
  availableSeats: 10, timeZone: 'Europe/Madrid', startsAt: '2027-06-04T08:00:00Z', ...more,
});
const apiError = (status, code) => Object.assign(new Error(code), { status, code });

let previousLang, previousEnv, root;
beforeEach(() => {
  previousEnv = globalThis.IS_REACT_ACT_ENVIRONMENT;
  globalThis.IS_REACT_ACT_ENVIRONMENT = true;
  previousLang = lang;
  setLanguage('es');
  jest.clearAllMocks();
  jest.spyOn(Date, 'now').mockReturnValue(NOW);
});
afterEach(() => {
  act(() => root.unmount());
  jest.restoreAllMocks();
  setLanguage(previousLang);
  globalThis.IS_REACT_ACT_ENVIRONMENT = previousEnv;
});

async function show(element) {
  root = createRoot();
  await act(async () => root.render(element));
}
const textOf = (node) => (typeof node === 'string' ? node : node.children.map(textOf).join(' '));
const text = () => textOf(root.container);
const button = (label) =>
  root.container.queryAll((n) => n.props.role === 'button' && n.props.accessibilityLabel?.startsWith(label))[0];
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

function AuthorDates({ initial }) {
  const [dates, setDates] = React.useState(initial);
  return React.createElement(Dates, {
    tour: { id: 't1', durationMinutes: 120, capacity: 10 }, dates, isAuthor: true, onSelect: jest.fn(), onChange: setDates,
  });
}

describe('las fechas, para quien organiza', () => {
  test('pulsar una fecha permite cancelarla, y desaparece de la lista', async () => {
    await show(React.createElement(AuthorDates, { initial: [departure(), departure({ id: 'd2', date: '2027-06-09', startsAt: '2027-06-09T08:00:00Z' })] }));
    await press('Cancelar la salida del vie 4 jun');
    await press('Sí, cancelar la salida');

    expect(cancelOccurrence).toHaveBeenCalledWith('t1', 'd1', undefined);
    expect(button('Cancelar la salida del vie 4 jun')).toBeUndefined();
    expect(button('Cancelar la salida del mié 9 jun')).toBeDefined();
  });

  test('si alguien reserva mientras tanto, enseña cuántas plazas hay antes de volver a preguntar', async () => {
    await show(React.createElement(AuthorDates, { initial: [departure()] }));
    await press('Cancelar la salida del');
    expect(text()).not.toContain('Plazas reservadas que se cancelarán');
    cancelOccurrence.mockRejectedValueOnce(apiError(409, 'FORCE_MAJEURE_REQUIRED'));
    getOccurrences.mockResolvedValueOnce([departure({ availableSeats: 7 })]);

    await press('Sí, cancelar la salida');

    expect(text()).toContain('Plazas reservadas que se cancelarán: 3.');
    await press('Mal tiempo');
    await press('Sí, cancelar la salida');
    expect(cancelOccurrence).toHaveBeenLastCalledWith('t1', 'd1', { category: 'WEATHER' });
  });

  test('si la fecha ya estaba cancelada, la quita de la lista', async () => {
    await show(React.createElement(AuthorDates, { initial: [departure()] }));
    await press('Cancelar la salida del');
    cancelOccurrence.mockRejectedValueOnce(apiError(404, 'OCCURRENCE_NOT_FOUND'));

    await press('Sí, cancelar la salida');

    expect(mockToast).toHaveBeenCalledTimes(1);
    expect(button('Cancelar la salida del')).toBeUndefined();
  });
});

describe('Mis reservas', () => {
  const booking = {
    id: 'b1', tourId: 't1', tourName: 'Barrio Gótico', tourRemoved: false, seats: 2, totalPrice: 36, status: 'CONFIRMED',
    createdAt: '2027-05-01T08:00:00Z', cancellableUntil: '2027-06-03T08:00:00Z',
    departure: { ...departure(), occurrenceId: 'd1' },
  };
  const byAuthor = { ...booking, status: 'CANCELLED', cancelReason: 'FORCE_MAJEURE', cancelCategory: 'WEATHER' };

  test('dice por qué se canceló', async () => {
    getMyBookings.mockResolvedValue([byAuthor]);
    await show(React.createElement(Bookings));
    expect(text()).toContain('Se canceló por causa mayor. Motivo: Mal tiempo.');
  });

  test('si el autor la canceló antes, al fallar se ve cómo ha quedado', async () => {
    getMyBookings.mockResolvedValueOnce([booking]).mockResolvedValue([byAuthor]);
    cancelBooking.mockRejectedValueOnce(apiError(409, 'BOOKING_CANCELLATION_NOT_ALLOWED'));
    await show(React.createElement(Bookings));
    expect(text()).toContain('Próximas');

    await press('Cancelar reserva');
    await press('Sí, cancelar');

    expect(text()).toContain('Canceladas');
    expect(text()).toContain('Motivo: Mal tiempo.');
  });
});
