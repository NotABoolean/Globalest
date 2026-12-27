function createMemoryStorage() {
  const data = new Map();
  return {
    getItem: jest.fn((key) => (data.has(key) ? data.get(key) : null)),
    setItem: jest.fn((key, value) => {
      data.set(key, String(value));
    }),
    removeItem: jest.fn((key) => {
      data.delete(key);
    }),
  };
}

function createBlockedStorage() {
  const securityError = () => {
    const err = new Error('Storage blocked');
    err.name = 'SecurityError';
    return err;
  };
  return {
    getItem: jest.fn(() => {
      throw securityError();
    }),
    setItem: jest.fn(() => {
      throw securityError();
    }),
    removeItem: jest.fn(() => {
      throw securityError();
    }),
  };
}

function createFakeWindow(localStorage) {
  const listeners = new Map();
  return {
    localStorage,
    addEventListener: jest.fn((type, handler) => {
      if (!listeners.has(type)) listeners.set(type, new Set());
      listeners.get(type).add(handler);
    }),
    removeEventListener: jest.fn((type, handler) => {
      listeners.get(type)?.delete(handler);
    }),
    dispatch(type, event) {
      for (const handler of listeners.get(type) ?? []) handler(event);
    },
  };
}

function defineGlobal(name, value) {
  const previous = Object.getOwnPropertyDescriptor(globalThis, name);
  Object.defineProperty(globalThis, name, {
    configurable: true,
    writable: true,
    value,
  });
  return () => {
    if (previous) Object.defineProperty(globalThis, name, previous);
    else delete globalThis[name];
  };
}

describe('tokenStore.web', () => {
  let restoreWindow;
  let restoreNavigator;

  afterEach(() => {
    restoreWindow?.();
    restoreWindow = null;
    restoreNavigator?.();
    restoreNavigator = null;
    jest.resetModules();
  });

  test('guarda, lee y borra la marca de sesión en localStorage', async () => {
    const storage = createMemoryStorage();
    restoreWindow = defineGlobal('window', createFakeWindow(storage));
    jest.resetModules();
    const store = require('../tokenStore.web');

    await store.saveToken('ana');
    expect(storage.setItem).toHaveBeenCalledWith('globalest.session', 'ana');
    await expect(store.loadToken()).resolves.toBe('ana');

    await store.saveToken(null);
    expect(storage.removeItem).toHaveBeenCalledWith('globalest.session');
    await expect(store.loadToken()).resolves.toBeNull();
  });

  test('si otra pestaña borra globalest.session de localStorage, loadToken devuelve null', async () => {
    const storage = createMemoryStorage();
    restoreWindow = defineGlobal('window', createFakeWindow(storage));
    jest.resetModules();
    const store = require('../tokenStore.web');

    await store.saveToken('ana');
    storage.removeItem('globalest.session');
    await expect(store.loadToken()).resolves.toBeNull();
  });

  test('si localStorage lanza SecurityError, usa memoria sin fallar', async () => {
    const storage = createBlockedStorage();
    restoreWindow = defineGlobal('window', createFakeWindow(storage));
    jest.resetModules();
    const store = require('../tokenStore.web');

    await expect(store.saveToken('lucia')).resolves.toBeUndefined();
    await expect(store.loadToken()).resolves.toBe('lucia');

    await expect(store.saveToken(null)).resolves.toBeUndefined();
    await expect(store.loadToken()).resolves.toBeNull();
  });

  test('onSessionChangeElsewhere solo avisa con globalest.session y respeta la baja', () => {
    const fakeWindow = createFakeWindow(createMemoryStorage());
    restoreWindow = defineGlobal('window', fakeWindow);
    jest.resetModules();
    const { onSessionChangeElsewhere } = require('../tokenStore.web');

    const listener = jest.fn();
    const unsubscribe = onSessionChangeElsewhere(listener);

    fakeWindow.dispatch('storage', { key: 'globalest.tema' });
    expect(listener).not.toHaveBeenCalled();

    fakeWindow.dispatch('storage', { key: 'globalest.session' });
    expect(listener).toHaveBeenCalledTimes(1);

    unsubscribe();
    fakeWindow.dispatch('storage', { key: 'globalest.session' });
    expect(listener).toHaveBeenCalledTimes(1);
  });

  test('inTurn usa navigator.locks cuando existe y ejecuta directamente cuando falta', async () => {
    const task = jest.fn(async () => 'ok');
    const request = jest.fn(async (name, fn) => fn());
    restoreNavigator = defineGlobal('navigator', { locks: { request } });
    jest.resetModules();
    let { inTurn } = require('../tokenStore.web');

    await expect(inTurn(task)).resolves.toBe('ok');
    expect(request).toHaveBeenCalledWith('globalest.refresh', task);

    restoreNavigator();
    restoreNavigator = defineGlobal('navigator', {});
    jest.resetModules();
    ({ inTurn } = require('../tokenStore.web'));

    const directTask = jest.fn(async () => 'directo');
    await expect(inTurn(directTask)).resolves.toBe('directo');
    expect(directTask).toHaveBeenCalledTimes(1);
  });
});

describe('prefs.web', () => {
  let restoreWindow;

  afterEach(() => {
    restoreWindow?.();
    restoreWindow = null;
    jest.resetModules();
  });

  test('lee, escribe con prefijo globalest. y borra con null', () => {
    const storage = createMemoryStorage();
    restoreWindow = defineGlobal('window', createFakeWindow(storage));
    jest.resetModules();
    const { readPref, writePref } = require('../prefs.web');

    writePref('idioma', 'ca');
    expect(storage.setItem).toHaveBeenCalledWith('globalest.idioma', 'ca');
    expect(readPref('idioma')).toBe('ca');

    writePref('idioma', null);
    expect(storage.removeItem).toHaveBeenCalledWith('globalest.idioma');
    expect(readPref('idioma')).toBeNull();
  });

  test('si localStorage falla, readPref devuelve null y writePref no lanza', () => {
    restoreWindow = defineGlobal('window', createFakeWindow(createBlockedStorage()));
    jest.resetModules();
    const { readPref, writePref } = require('../prefs.web');

    expect(readPref('tema')).toBeNull();
    expect(() => writePref('tema', 'oscuro')).not.toThrow();
    expect(() => writePref('tema', null)).not.toThrow();
  });
});

describe('restart.cameFromSettings', () => {
  let originalOS;

  beforeEach(() => {
    jest.resetModules();
    originalOS = require('react-native').Platform.OS;
  });

  afterEach(() => {
    require('react-native').Platform.OS = originalOS;
    jest.dontMock('../prefs');
  });

  test('en móvil devuelve true una sola vez si volver es ajustes y borra la preferencia', () => {
    require('react-native').Platform.OS = 'android';
    let value = 'ajustes';
    const readPref = jest.fn(() => value);
    const writePref = jest.fn((_, next) => {
      value = next;
    });
    jest.doMock('../prefs', () => ({ readPref, writePref }));
    const { cameFromSettings } = require('../restart');

    expect(cameFromSettings()).toBe(true);
    expect(writePref).toHaveBeenCalledWith('volver', null);
    expect(cameFromSettings()).toBe(false);
  });

  test('en la web devuelve false sin leer ni borrar la preferencia', () => {
    require('react-native').Platform.OS = 'web';
    const readPref = jest.fn(() => 'ajustes');
    const writePref = jest.fn();
    jest.doMock('../prefs', () => ({ readPref, writePref }));
    const { cameFromSettings } = require('../restart');

    expect(cameFromSettings()).toBe(false);
    expect(readPref).not.toHaveBeenCalled();
    expect(writePref).not.toHaveBeenCalled();
  });
});

describe('exploreReset', () => {
  test('requestExploreReset avisa a los oyentes activos y respeta la baja', () => {
    const { onExploreReset, requestExploreReset } = require('../exploreReset');
    const active = jest.fn();
    const unsubscribed = jest.fn();
    const stopActive = onExploreReset(active);
    const stopOther = onExploreReset(unsubscribed);

    stopOther();
    requestExploreReset();
    expect(active).toHaveBeenCalledTimes(1);
    expect(unsubscribed).not.toHaveBeenCalled();

    stopActive();
    requestExploreReset();
    expect(active).toHaveBeenCalledTimes(1);
  });
});

describe('tokenStore nativo', () => {
  test('onSessionChangeElsewhere devuelve baja segura e inTurn devuelve el resultado de la tarea', async () => {
    const { inTurn, onSessionChangeElsewhere } = require('../tokenStore');
    const unsubscribe = onSessionChangeElsewhere(() => {});
    expect(() => unsubscribe()).not.toThrow();
    await expect(inTurn(async () => 'listo')).resolves.toBe('listo');
  });
});
