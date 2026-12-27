import React, { act } from 'react';
import { createRoot } from 'test-renderer';
import { ToastProvider, useToast } from '../toast';

jest.mock('react-native-safe-area-context', () => ({
  useSafeAreaInsets: () => ({ top: 0, bottom: 16, left: 0, right: 0 }),
}));
jest.mock('react-native-reanimated', () => {
  const { View } = require('react-native');
  const anim = { duration: () => ({}) };
  return { __esModule: true, default: { View }, FadeInDown: anim, FadeOut: anim };
});

let prevActEnv;
let roots;

beforeEach(() => {
  prevActEnv = globalThis.IS_REACT_ACT_ENVIRONMENT;
  globalThis.IS_REACT_ACT_ENVIRONMENT = true;
  jest.useFakeTimers();
  roots = [];
});

afterEach(() => {
  for (const root of roots) {
    act(() => {
      root.unmount();
    });
  }
  jest.useRealTimers();
  globalThis.IS_REACT_ACT_ENVIRONMENT = prevActEnv;
});

function mountToast() {
  let show;
  function Probe() {
    show = useToast();
    return null;
  }
  const root = createRoot();
  roots.push(root);
  act(() => {
    root.render(React.createElement(ToastProvider, null, React.createElement(Probe)));
  });
  return {
    container: root.container,
    show: (what) =>
      act(() => {
        show(what);
      }),
  };
}

function collectText(node) {
  if (typeof node === 'string') return node;
  return node.children.map(collectText).join('');
}

function findNotice(container) {
  return container.queryAll(
    (node) => node.props.role === 'status' || node.props.role === 'alert',
  )[0];
}

function findDismissButton(container) {
  return container.queryAll(
    (node) => typeof node.props.accessibilityLabel === 'string' && typeof node.props.onResponderRelease === 'function',
  )[0];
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
    node.props.onResponderGrant?.(event);
    node.props.onResponderRelease?.(event);
  });
}

test('un aviso de texto usa role status polite y desaparece justo a los 4000 ms', () => {
  const { container, show } = mountToast();
  show('Reserva cancelada');

  const notice = findNotice(container);
  expect(notice.props.role).toBe('status');
  expect(notice.props.accessibilityLiveRegion).toBe('polite');
  expect(collectText(container)).toContain('Reserva cancelada');

  act(() => {
    jest.advanceTimersByTime(3999);
  });
  expect(findNotice(container)).toBeDefined();

  act(() => {
    jest.advanceTimersByTime(1);
  });
  expect(findNotice(container)).toBeUndefined();
});

test('un error con violations usa role alert assertive, muestra detalles y dura 8000 ms', () => {
  const { container, show } = mountToast();
  const err = Object.assign(new Error('Datos incorrectos'), {
    violations: [
      { field: 'email', message: 'Correo no válido' },
      { field: 'password', message: 'Demasiado corta' },
    ],
  });
  show(err);

  const notice = findNotice(container);
  expect(notice.props.role).toBe('alert');
  expect(notice.props.accessibilityLiveRegion).toBe('assertive');
  const text = collectText(container);
  expect(text).toContain('Datos incorrectos');
  expect(text).toContain('Correo no válido');
  expect(text).toContain('Demasiado corta');

  act(() => {
    jest.advanceTimersByTime(4000);
  });
  expect(findNotice(container)).toBeDefined();

  act(() => {
    jest.advanceTimersByTime(4000);
  });
  expect(findNotice(container)).toBeUndefined();
});

test('un fallo que no es un Error se avisa como error, con un texto genérico', () => {
  const { container, show } = mountToast();
  show({ status: 500 });

  expect(findNotice(container).props.role).toBe('alert');
  expect(collectText(container)).toBe('Algo ha fallado en el servidor. Inténtalo otra vez.');

  act(() => {
    jest.advanceTimersByTime(4000);
  });
  expect(findNotice(container)).toBeDefined();
});

test('la cola FIFO conserva como máximo los 3 últimos avisos y avanzar los cierra en orden', () => {
  const { container, show } = mountToast();
  show('Aviso 1');
  show('Aviso 2');
  show('Aviso 3');
  show('Aviso 4');

  expect(collectText(container)).toContain('Aviso 2');

  press(findDismissButton(container));
  expect(collectText(container)).toContain('Aviso 3');

  press(findDismissButton(container));
  expect(collectText(container)).toContain('Aviso 4');

  press(findDismissButton(container));
  expect(findNotice(container)).toBeUndefined();
});
