import React, { act } from 'react';
import { router } from 'expo-router';
import { createRoot } from 'test-renderer';
import MapSearch from '../components/MapSearch';
import RouteSketch, { sketchPoints } from '../components/RouteSketch';
import TourCard, { tourFacts } from '../components/TourCard';
import { lang, setLanguage } from '../i18n';

jest.mock('react-native-reanimated', () => {
  const { View } = require('react-native');
  return {
    __esModule: true,
    default: { View, createAnimatedComponent: (Comp) => Comp },
    Easing: { cubic: (x) => x, inOut: (fn) => fn },
    ReduceMotion: { System: 'system' },
    useAnimatedProps: (fn) => fn(),
    useSharedValue: (initial) => ({ value: initial }),
    withTiming: (value) => value,
  };
});
jest.mock('@expo/vector-icons/Feather', () => () => null);
jest.mock('expo-router', () => ({ router: { push: jest.fn() } }));
jest.mock('expo-image', () => ({ Image: () => null }));
jest.mock('react-native-svg', () => {
  const ReactLib = require('react');
  const host = (name) => ({ children, ...props }) => ReactLib.createElement(name, props, children);
  return {
    __esModule: true,
    default: host('Svg'),
    Circle: host('Circle'),
    Path: host('Path'),
  };
});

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

describe('RouteSketch', () => {
  test('sketchPoints corrige la longitud por cos(lat) e invierte la latitud', () => {
    const [equator, north] = sketchPoints([
      { latitude: 0, longitude: 10 },
      { latitude: 60, longitude: 10 },
    ]);
    expect(equator[0]).toBeCloseTo(10, 6);
    expect(Math.abs(equator[1])).toBe(0);
    expect(north[0]).toBeCloseTo(5, 6);
    expect(north[1]).toBe(-60);
  });

  test('con puntos idénticos genera un path SVG válido sin NaN', () => {
    const container = render(
      React.createElement(RouteSketch, { points: [[1, 2], [1, 2]], width: 100, height: 100 }),
    );
    const paths = container.queryAll((n) => n.type === 'Path');
    expect(paths.length).toBeGreaterThanOrEqual(1);
    for (const path of paths) {
      expect(typeof path.props.d).toBe('string');
      expect(path.props.d.length).toBeGreaterThan(0);
      expect(path.props.d).not.toContain('NaN');
    }
  });
});

describe('TourCard', () => {
  test('tourFacts omite el contador con 0 o 1 parada y lo incluye desde 2', () => {
    expect(tourFacts({ durationMinutes: 90, stops: [] })).toBe('1 h 30 min');
    expect(tourFacts({ durationMinutes: 90, stops: [{}] })).toBe('1 h 30 min');
    expect(tourFacts({ durationMinutes: 90, stops: [{}, {}, {}] })).toBe('1 h 30 min · 3 paradas');
  });

  test('un borrador sin id no navega al pulsar y pinta precios gratis y de pago', () => {
    const freeDraft = { name: 'Paseo libre', price: 0, durationMinutes: 60 };
    const freeContainer = render(React.createElement(TourCard, { tour: freeDraft }));
    expect(collectText(freeContainer)).toContain('Gratis');
    press(freeContainer.queryAll((n) => n.props.role === 'link')[0]);
    expect(router.push).not.toHaveBeenCalled();

    const paidDraft = { name: 'Ruta tapas', price: 25, durationMinutes: 120, authorUsername: 'ana' };
    const vertical = render(React.createElement(TourCard, { tour: paidDraft }));
    expect(collectText(vertical)).toContain('Desde 25 € por persona');

    const horizontal = render(React.createElement(TourCard, { tour: paidDraft, row: true }));
    expect(collectText(horizontal)).toContain('Desde 25 €');
    expect(collectText(horizontal)).not.toContain('por persona');
  });
});

describe('MapSearch', () => {
  test('placesFirst ordena las opciones y decide qué acción ejecuta Intro', () => {
    const onPlace = jest.fn();
    const onTours = jest.fn();
    const firstPlace = render(
      React.createElement(MapSearch, { value: '', placesFirst: true, onPlace, onTours }),
    );
    const inputA = firstPlace.queryAll((n) => n.type === 'TextInput')[0];
    act(() => {
      inputA.props.onChangeText('Barcelona');
    });
    const labelsA = firstPlace
      .queryAll((n) => n.props.role === 'button' && typeof n.props.accessibilityLabel === 'string')
      .map((n) => n.props.accessibilityLabel)
      .filter((label) => label.includes('Barcelona'));
    expect(labelsA).toEqual(['Ir a «Barcelona»', 'Tours de «Barcelona»']);

    act(() => {
      inputA.props.onSubmitEditing();
    });
    expect(onPlace).toHaveBeenCalledWith('Barcelona');
    expect(onTours).not.toHaveBeenCalled();

    const onPlaceB = jest.fn();
    const onToursB = jest.fn();
    const firstTours = render(
      React.createElement(MapSearch, { value: '', placesFirst: false, onPlace: onPlaceB, onTours: onToursB }),
    );
    const inputB = firstTours.queryAll((n) => n.type === 'TextInput')[0];
    act(() => {
      inputB.props.onChangeText('Barcelona');
    });
    const labelsB = firstTours
      .queryAll((n) => n.props.role === 'button' && typeof n.props.accessibilityLabel === 'string')
      .map((n) => n.props.accessibilityLabel)
      .filter((label) => label.includes('Barcelona'));
    expect(labelsB).toEqual(['Tours de «Barcelona»', 'Ir a «Barcelona»']);

    act(() => {
      inputB.props.onSubmitEditing();
    });
    expect(onToursB).toHaveBeenCalledWith('Barcelona');
    expect(onPlaceB).not.toHaveBeenCalled();
  });

  test('el botón de borrar vacía el campo y solo llama a onTours("") si había filtro previo', () => {
    const onToursEmpty = jest.fn();
    const empty = render(
      React.createElement(MapSearch, { value: '', onPlace: jest.fn(), onTours: onToursEmpty }),
    );
    const inputEmpty = empty.queryAll((n) => n.type === 'TextInput')[0];
    act(() => {
      inputEmpty.props.onChangeText('tapas');
    });
    press(empty.queryAll((n) => n.props.accessibilityLabel === 'Borrar la búsqueda')[0]);
    expect(empty.queryAll((n) => n.type === 'TextInput')[0].props.value).toBe('');
    expect(onToursEmpty).not.toHaveBeenCalled();

    const onToursFilled = jest.fn();
    const filled = render(
      React.createElement(MapSearch, { value: 'tapas', onPlace: jest.fn(), onTours: onToursFilled }),
    );
    press(filled.queryAll((n) => n.props.accessibilityLabel === 'Borrar la búsqueda')[0]);
    expect(filled.queryAll((n) => n.type === 'TextInput')[0].props.value).toBe('');
    expect(onToursFilled).toHaveBeenCalledWith('');
  });
});

describe('PasswordField', () => {
  const PasswordField = require('../components/PasswordField').default;
  const bar = (container) => container.queryAll((node) => node.props.role === 'progressbar')[0];
  const input = (container) => container.queryAll((node) => 'secureTextEntry' in node.props)[0];

  test('solo enseña la barra al elegir contraseña, y no deja que el corrector la toque', () => {
    const login = render(React.createElement(PasswordField, { field: { value: 'el gato negro salta' } }));
    expect(bar(login)).toBeUndefined();
    expect(input(login).props).toMatchObject({ secureTextEntry: true, autoCorrect: false, spellCheck: false });

    const chosen = render(React.createElement(PasswordField, { isNew: true, field: { value: 'el gato negro salta' } }));
    expect(bar(chosen).props).toMatchObject({ 'aria-valuenow': 100, 'aria-valuetext': 'Muy buena.' });
  });
});
