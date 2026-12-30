import React, { act } from 'react';
import { createRoot } from 'test-renderer';
import { getAssistantUsage, recommendTours } from '../api';
import Assistant from '../app/asistente';
import { lang, setLanguage } from '../i18n';

// La pantalla del asistente, montada entera con la API simulada.

let mockUser = { id: 'u1' };
let mockEnabled = true;
const mockPush = jest.fn();
const mockNavigate = jest.fn();
jest.mock('react-native-reanimated', () => {
  const { View } = require('react-native');
  const anim = { duration: () => anim, delay: () => anim };
  const shared = (value) => ({ value });
  return {
    __esModule: true, default: { View, createAnimatedComponent: (C) => C }, FadeInDown: anim, LinearTransition: anim,
    useSharedValue: shared, useAnimatedStyle: () => ({}), useAnimatedProps: () => ({}), withTiming: (v) => v,
    withDelay: (_, v) => v, useReducedMotion: () => true, Easing: { out: () => null, inOut: () => null, cubic: null },
  };
});
jest.mock('@expo/vector-icons/Feather', () => () => null);
jest.mock('expo-router', () => ({
  router: { push: (...args) => mockPush(...args), navigate: (...args) => mockNavigate(...args) },
  Redirect: ({ href }) => `redirect:${href}`,
}));
jest.mock('../api', () => ({
  __esModule: true, get ASSISTANT_ENABLED() { return mockEnabled; }, recommendTours: jest.fn(), getAssistantUsage: jest.fn(),
  imageUrl: (url) => url,
}));
jest.mock('../session', () => ({ useSession: () => ({ user: mockUser, ready: true }) }));
jest.mock('../seo/SeoHead', () => () => null);
jest.mock('../components/SubPage', () => ({ title, children }) => [title, children]);
jest.mock('../components/TourCard', () => {
  const { Pressable, Text } = require('react-native');
  return function TourCard({ tour }) {
    return <Pressable role="link" accessibilityLabel={tour.name}><Text>{`${tour.name} ${tour.price} €`}</Text></Pressable>;
  };
});

const tour = { id: 't1', name: 'Paseo nocturno', price: 18, durationMinutes: 120, imageUrls: [] };
const reply = (more) => ({
  route: 'MODEL', remainingToday: 18,
  recommendations: [{ tour, reason: 'Va de historia.', quote: 'cuando cae la luz' }], ...more,
});
const apiError = (status, code, message) => Object.assign(new Error(message), { status, code });

let previousLang, previousEnv, root;
beforeEach(() => {
  previousEnv = globalThis.IS_REACT_ACT_ENVIRONMENT;
  globalThis.IS_REACT_ACT_ENVIRONMENT = true;
  previousLang = lang;
  setLanguage('es');
  jest.resetAllMocks();
  mockUser = { id: 'u1' };
  mockEnabled = true;
  getAssistantUsage.mockResolvedValue({ remainingToday: 19 });
  recommendTours.mockResolvedValue(reply());
});
afterEach(() => {
  act(() => root.unmount());
  setLanguage(previousLang);
  globalThis.IS_REACT_ACT_ENVIRONMENT = previousEnv;
});

async function show() {
  root = createRoot();
  await act(async () => root.render(<Assistant />));
}
const textOf = (node) => (typeof node === 'string' ? node : node.children.map(textOf).join(' '));
const text = () => textOf(root.container);
const button = (label) =>
  root.container.queryAll((n) => n.props.role === 'button' && n.props.accessibilityLabel === label)[0];
const input = () => root.container.queryAll((n) => typeof n.props.onChangeText === 'function' || n.type === 'TextInput')[0];
const type = (value) => act(async () => input().props.onChangeText(value));
function tap(label) {
  const node = button(label);
  const event = {
    nativeEvent: { identifier: 1, locationX: 0, locationY: 0, pageX: 0, pageY: 0, timestamp: 0, touches: [], changedTouches: [] },
    currentTarget: { measure: () => {} }, timeStamp: 0, persist: () => {}, preventDefault: () => {}, stopPropagation: () => {},
  };
  if (node.props.onStartShouldSetResponder && !node.props.onStartShouldSetResponder(event)) return;
  node.props.onResponderGrant?.(event);
  node.props.onResponderRelease?.(event);
}
const press = (label) => act(async () => tap(label));
async function ask(wish = 'algo tranquilo con historia') {
  await type(wish);
  await press('Buscar');
}

test('apagado, vuelve al mapa y no llama a nadie', async () => {
  mockEnabled = false;
  await show();
  expect(text()).toContain('redirect:/');
  expect(getAssistantUsage).not.toHaveBeenCalled();
});

test('sin sesión pide entrar y no enseña el campo', async () => {
  mockUser = null;
  await show();
  expect(text()).toContain('Entra en tu cuenta para probar el asistente.');
  expect(input()).toBeUndefined();
  expect(getAssistantUsage).not.toHaveBeenCalled();
});

test('avisa de que la frase sale a un servicio de IA', async () => {
  await show();
  expect(text()).toContain('Tu frase se envía a un servicio de IA. No escribas datos personales.');
  expect(text()).toContain('Consultas que te quedan hoy: 19');
});

test('enseña el tour con su motivo y su cita', async () => {
  await show();
  await ask();
  expect(recommendTours).toHaveBeenCalledWith('algo tranquilo con historia', 'es');
  expect(text()).toContain('Paseo nocturno 18 €');
  expect(text()).toContain('Va de historia.');
  expect(text()).toContain('«cuando cae la luz»');
  expect(text()).toContain('Consultas que te quedan hoy: 18');
});

test('sin motivo queda la cita, sin huecos raros', async () => {
  recommendTours.mockResolvedValue(reply({ recommendations: [{ tour, reason: null, quote: 'cuando cae la luz' }] }));
  await show();
  await ask();
  expect(text()).toContain('«cuando cae la luz»');
  expect(text()).not.toContain('null');
});

test('dice cuándo ha contestado el buscador y no la IA', async () => {
  recommendTours.mockResolvedValue(reply({ route: 'SEARCH', recommendations: [{ tour, reason: null, quote: null }] }));
  await show();
  await ask('tapas');
  expect(text()).toContain('Resultados del buscador, sin IA');
  expect(text().match(/«/g)).toHaveLength(1); // solo la frase enviada, ninguna cita vacía
});

test('si nada encaja, lo dice', async () => {
  recommendTours.mockResolvedValue(reply({ route: 'NOTHING', recommendations: [] }));
  await show();
  await ask();
  expect(text()).toContain('No he encontrado ningún tour que encaje. Prueba a contarlo de otra forma.');
});

test.each([[503, 'ASSISTANT_UNAVAILABLE'], [429, 'ASSISTANT_PERSONAL_LIMIT']])('con un %i ofrece el buscador', async (status, code) => {
  recommendTours.mockRejectedValue(apiError(status, code, 'Prueba con el buscador.'));
  await show();
  await ask();
  expect(text()).toContain('Prueba con el buscador.');
  expect(text()).not.toContain('No he encontrado');
  await press('Ir al buscador');
  expect(mockNavigate).toHaveBeenCalledWith('/');
});

test('tras un fallo vuelve a preguntar cuántas quedan: esa consulta también cuenta', async () => {
  getAssistantUsage.mockResolvedValueOnce({ remainingToday: 19 }).mockResolvedValueOnce({ remainingToday: 18 });
  recommendTours.mockRejectedValue(apiError(503, 'ASSISTANT_UNAVAILABLE', 'Prueba con el buscador.'));
  await show();
  await ask();
  expect(text()).toContain('Consultas que te quedan hoy: 18');
});

test('un recuento lento no pisa el de la respuesta', async () => {
  let slow;
  getAssistantUsage.mockReturnValue(new Promise((resolve) => { slow = resolve; }));
  await show();
  await ask();
  await act(async () => slow({ remainingToday: 19 }));
  expect(text()).toContain('Consultas que te quedan hoy: 18');
});

test('dos pulsaciones seguidas son una consulta', async () => {
  let finish;
  recommendTours.mockReturnValue(new Promise((resolve) => { finish = resolve; }));
  await show();
  await type('algo tranquilo');
  await act(async () => { tap('Buscar'); tap('Buscar'); });
  expect(recommendTours).toHaveBeenCalledTimes(1);
  await act(async () => finish(reply()));
});

test('el resultado lleva la frase enviada, aunque cambie el campo', async () => {
  let finish;
  recommendTours.mockReturnValue(new Promise((resolve) => { finish = resolve; }));
  await show();
  await ask('algo tranquilo');
  await type('otra cosa distinta');
  await act(async () => finish(reply()));
  expect(text()).toContain('«algo tranquilo»');
  expect(text()).not.toContain('«otra cosa distinta»');
});

test('una frase de dos letras no se envía', async () => {
  await show();
  await ask(' ay ');
  expect(recommendTours).not.toHaveBeenCalled();
});

test('si no sabe cuántas quedan, funciona igual', async () => {
  getAssistantUsage.mockRejectedValue(new Error('sin red'));
  await show();
  expect(text()).not.toContain('Consultas que te quedan hoy');
  await ask();
  expect(text()).toContain('Paseo nocturno');
});
