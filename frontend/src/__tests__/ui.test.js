import React, { act } from 'react';
import { createRoot } from 'test-renderer';
import { Button, Choice, Dropdown, Field, Stepper, T } from '../components/ui';
import { lang, setLanguage } from '../i18n';

jest.mock('react-native-reanimated', () => {
  const { View } = require('react-native');
  return { __esModule: true, default: { View } };
});
jest.mock('@expo/vector-icons/Feather', () => () => null);

let prevActEnv;
let prevLang;
let roots;

beforeEach(() => {
  prevActEnv = globalThis.IS_REACT_ACT_ENVIRONMENT;
  globalThis.IS_REACT_ACT_ENVIRONMENT = true;
  prevLang = lang;
  setLanguage('es');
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

function findButtonByLabel(container, label) {
  return container.queryAll(
    (node) => node.props.accessibilityLabel === label && (node.props.role === 'button' || node.props.role === 'radio'),
  )[0];
}

function isDisabled(node) {
  return Boolean(node.props.disabled || node.props.accessibilityState?.disabled);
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
    currentTarget: { measure: (_cb) => {} },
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

test('T asigna role heading y aria-level según la variante', () => {
  const container = render(
    React.createElement(
      React.Fragment,
      null,
      React.createElement(T, { variant: 'hero' }, 'Héroe'),
      React.createElement(T, { variant: 'title' }, 'Título'),
      React.createElement(T, { variant: 'heading' }, 'Apartado'),
      React.createElement(T, { variant: 'body' }, 'Párrafo'),
    ),
  );

  const byText = (text) => container.queryAll((node) => node.type === 'Text' && collectText(node) === text)[0];
  expect([byText('Héroe').props.role, byText('Héroe').props['aria-level']]).toEqual(['heading', 1]);
  expect([byText('Título').props.role, byText('Título').props['aria-level']]).toEqual(['heading', 1]);
  expect([byText('Apartado').props.role, byText('Apartado').props['aria-level']]).toEqual(['heading', 2]);
  expect(byText('Párrafo').props.role).toBeUndefined();
});

test('Button ejecuta onPress activo y lo bloquea con loading o disabled', () => {
  const onPress = jest.fn();
  const active = render(React.createElement(Button, { title: 'Reservar', onPress }));
  const activeBtn = findButtonByLabel(active, 'Reservar');
  expect(isDisabled(activeBtn)).toBe(false);
  press(activeBtn);
  expect(onPress).toHaveBeenCalledTimes(1);

  const onLoading = jest.fn();
  const loading = render(React.createElement(Button, { title: 'Enviando', loading: true, onPress: onLoading }));
  const loadingBtn = findButtonByLabel(loading, 'Enviando');
  expect(isDisabled(loadingBtn)).toBe(true);
  expect(loadingBtn.props.accessibilityState?.busy).toBe(true);
  press(loadingBtn);
  expect(onLoading).not.toHaveBeenCalled();

  const onDisabled = jest.fn();
  const disabled = render(React.createElement(Button, { title: 'Bloqueado', disabled: true, onPress: onDisabled }));
  const disabledBtn = findButtonByLabel(disabled, 'Bloqueado');
  expect(isDisabled(disabledBtn)).toBe(true);
  expect(disabledBtn.props.accessibilityState?.busy).toBeUndefined();
  press(disabledBtn);
  expect(onDisabled).not.toHaveBeenCalled();
});

test('Stepper incrementa y decrementa por step, respeta min/max y usa format', () => {
  const onChange = jest.fn();
  const mid = render(
    React.createElement(Stepper, {
      label: 'Plazas',
      value: 5,
      min: 2,
      max: 10,
      step: 3,
      format: (n) => `${n} px`,
      onChange,
    }),
  );
  expect(collectText(mid)).toContain('5 px');
  press(findButtonByLabel(mid, 'Menos: Plazas'));
  press(findButtonByLabel(mid, 'Más: Plazas'));
  expect(onChange).toHaveBeenNthCalledWith(1, 2);
  expect(onChange).toHaveBeenNthCalledWith(2, 8);

  const atMin = render(
    React.createElement(Stepper, { label: 'Plazas', value: 2, min: 2, max: 10, onChange }),
  );
  expect(isDisabled(findButtonByLabel(atMin, 'Menos: Plazas'))).toBe(true);
  expect(isDisabled(findButtonByLabel(atMin, 'Más: Plazas'))).toBe(false);

  const atMax = render(
    React.createElement(Stepper, { label: 'Plazas', value: 10, min: 2, max: 10, onChange }),
  );
  expect(isDisabled(findButtonByLabel(atMax, 'Menos: Plazas'))).toBe(false);
  expect(isDisabled(findButtonByLabel(atMax, 'Más: Plazas'))).toBe(true);
});

test('Choice admite id null, marca aria-checked y solo avisa al cambiar de opción', () => {
  const onChange = jest.fn();
  const options = [
    { id: null, label: 'Automático' },
    { id: 'dark', label: 'Oscuro' },
  ];
  const container = render(
    React.createElement(Choice, { label: 'Apariencia', options, value: null, onChange }),
  );

  const autoBtn = findButtonByLabel(container, 'Automático');
  const darkBtn = findButtonByLabel(container, 'Oscuro');
  expect(autoBtn.props.accessibilityState?.checked).toBe(true);
  expect(darkBtn.props.accessibilityState?.checked).toBe(false);

  press(autoBtn);
  expect(onChange).not.toHaveBeenCalled();

  press(darkBtn);
  expect(onChange).toHaveBeenCalledWith('dark');
});

test('Dropdown enseña solo la elegida, abre la lista al pulsar y se cierra al elegir', () => {
  const onChange = jest.fn();
  const options = [
    { id: 'es', label: 'Español' },
    { id: 'it', label: 'Italiano' },
  ];
  const container = render(React.createElement(Dropdown, { label: 'Idioma', options, value: 'es', onChange }));
  const box = () => findButtonByLabel(container, 'Idioma: Español');
  const option = (label) => findButtonByLabel(container, label);

  expect(option('Italiano')).toBeUndefined();
  expect(box().props.accessibilityState?.expanded).toBe(false);

  press(box());
  expect(box().props.accessibilityState?.expanded).toBe(true);
  expect(option('Español').props.accessibilityState?.checked).toBe(true);
  expect(option('Italiano').props.accessibilityState?.checked).toBe(false);

  press(option('Español'));
  expect(onChange).not.toHaveBeenCalled();
  expect(option('Italiano')).toBeUndefined();

  press(box());
  press(option('Italiano'));
  expect(onChange).toHaveBeenCalledWith('it');
  expect(option('Italiano')).toBeUndefined();
});

test('Field muestra error con aria-invalid y oculta hint; sin error muestra hint', () => {
  const withError = render(
    React.createElement(Field, {
      label: 'Correo',
      hint: 'No lo compartimos.',
      error: 'Formato incorrecto.',
    }),
  );
  const errorInput = withError.queryAll((node) => node.type === 'TextInput')[0];
  expect(errorInput.props['aria-invalid']).toBe(true);
  expect(collectText(withError)).toContain('Formato incorrecto.');
  expect(collectText(withError)).not.toContain('No lo compartimos.');

  const onFocus = jest.fn();
  const onBlur = jest.fn();
  const clean = render(
    React.createElement(Field, {
      label: 'Correo',
      hint: 'No lo compartimos.',
      onFocus,
      onBlur,
    }),
  );
  const cleanInput = clean.queryAll((node) => node.type === 'TextInput')[0];
  expect(cleanInput.props['aria-invalid']).toBe(false);
  expect(collectText(clean)).toContain('No lo compartimos.');

  const focusEvent = { nativeEvent: {} };
  const blurEvent = { nativeEvent: {} };
  act(() => {
    cleanInput.props.onFocus(focusEvent);
    cleanInput.props.onBlur(blurEvent);
  });
  expect(onFocus).toHaveBeenCalledWith(focusEvent);
  expect(onBlur).toHaveBeenCalledWith(blurEvent);
});
