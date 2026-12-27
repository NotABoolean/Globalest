import React, { act } from 'react';
import { Linking } from 'react-native';
import { createRoot } from 'test-renderer';
import MapFrame from '../map/MapFrame';

let lastWebViewProps;

jest.mock('react-native-webview', () => {
  const ReactLib = require('react');
  return {
    WebView: ReactLib.forwardRef(function MockWebView(props, ref) {
      lastWebViewProps = props;
      ReactLib.useImperativeHandle(ref, () => ({ injectJavaScript: jest.fn() }));
      return null;
    }),
  };
});

let prevActEnv;
let roots;

beforeEach(() => {
  lastWebViewProps = null;
  prevActEnv = globalThis.IS_REACT_ACT_ENVIRONMENT;
  globalThis.IS_REACT_ACT_ENVIRONMENT = true;
  roots = [];
});

afterEach(() => {
  for (const { root, actFn } of roots) {
    actFn(() => {
      root.unmount();
    });
  }
  jest.restoreAllMocks();
  globalThis.IS_REACT_ACT_ENVIRONMENT = prevActEnv;
});

describe('MapFrame nativo', () => {
  function mountFrame(onMessage = jest.fn()) {
    const sendRef = { current: () => {} };
    const root = createRoot();
    roots.push({ root, actFn: act });
    act(() => {
      root.render(React.createElement(MapFrame, { sendRef, onMessage }));
    });
    return { onMessage, sendRef };
  }

  test('permite la URL base, abre fuera solo hosts HTTPS autorizados y bloquea el resto', () => {
    const openSpy = jest.spyOn(Linking, 'openURL').mockResolvedValue(true);
    mountFrame();
    const decide = lastWebViewProps.onShouldStartLoadWithRequest;

    expect(decide({ url: 'https://globalest.invalid/' })).toBe(true);
    expect(openSpy).not.toHaveBeenCalled();

    for (const url of ['https://www.openstreetmap.org/copyright', 'https://maplibre.org/']) {
      expect(decide({ url })).toBe(false);
      expect(openSpy).toHaveBeenLastCalledWith(url);
    }
    expect(openSpy).toHaveBeenCalledTimes(2);

    for (const url of [
      'http://www.openstreetmap.org/',
      'https://www.openstreetmap.org.evil.com/',
      'https://evil.example/',
      'javascript:alert(1)',
    ]) {
      expect(decide({ url })).toBe(false);
    }
    expect(openSpy).toHaveBeenCalledTimes(2);
  });

  test('onMessage reenvía JSON válido e ignora JSON malformado sin lanzar', () => {
    const { onMessage } = mountFrame();

    lastWebViewProps.onMessage({ nativeEvent: { data: JSON.stringify({ type: 'tour', id: 't-1' }) } });
    expect(onMessage).toHaveBeenCalledWith({ type: 'tour', id: 't-1' });

    expect(() => {
      lastWebViewProps.onMessage({ nativeEvent: { data: '{roto' } });
    }).not.toThrow();
    expect(onMessage).toHaveBeenCalledTimes(1);
  });
});

describe('MapFrame web', () => {
  const WebMapFrame = require('../map/MapFrame.web').default;
  const tour = JSON.stringify({ type: 'tour', id: 't-1' });
  const { addEventListener, removeEventListener } = globalThis;
  let listeners;

  beforeEach(() => {
    listeners = new Set();
    globalThis.addEventListener = (type, listener) => type === 'message' && listeners.add(listener);
    globalThis.removeEventListener = (type, listener) => type === 'message' && listeners.delete(listener);
  });

  afterEach(() => {
    globalThis.addEventListener = addEventListener;
    globalThis.removeEventListener = removeEventListener;
  });

  function mountFrame() {
    const onMessage = jest.fn();
    const sendRef = { current: () => {} };
    const root = createRoot();
    act(() => {
      root.render(React.createElement(WebMapFrame, { sendRef, onMessage }));
    });
    const [iframe] = root.container.queryAll((node) => node.type === 'iframe');
    iframe.contentWindow = { postMessage: jest.fn() }; // aquí no hay navegador que cree la ventana del iframe
    const arrive = (source, data) => listeners.forEach((listener) => listener({ source, data }));
    return { onMessage, sendRef, iframe, arrive, unmount: () => act(() => root.unmount()) };
  }

  test('habla solo con su propio mapa e ignora el mismo mensaje desde otra ventana', () => {
    const { onMessage, sendRef, iframe, arrive, unmount } = mountFrame();

    for (const other of [{ postMessage: () => {} }, globalThis, null]) arrive(other, tour);
    expect(onMessage).not.toHaveBeenCalled();

    arrive(iframe.contentWindow, tour);
    expect(onMessage).toHaveBeenCalledWith({ type: 'tour', id: 't-1' });

    sendRef.current({ type: 'select', id: 't-1' });
    expect(iframe.contentWindow.postMessage).toHaveBeenCalledWith('{"type":"select","id":"t-1"}', '*');

    unmount();
    expect(listeners.size).toBe(0);
  });

  test('ignora lo que no es texto y el JSON roto', () => {
    const { onMessage, iframe, arrive, unmount } = mountFrame();

    arrive(iframe.contentWindow, [tour]); // JSON.parse lo aceptaría: convierte la lista en texto
    expect(() => arrive(iframe.contentWindow, '{roto')).not.toThrow();
    expect(onMessage).not.toHaveBeenCalled();
    unmount();
  });

  test('el mapa sigue encerrado: su sandbox no lleva allow-same-origin', () => {
    const { iframe, unmount } = mountFrame();
    expect(iframe.props.sandbox.split(' ')).toEqual(['allow-scripts', 'allow-popups', 'allow-popups-to-escape-sandbox']);
    unmount();
  });
});

describe('MapView protocolo de mensajes', () => {
  afterEach(() => {
    jest.dontMock('../map/MapFrame');
    jest.dontMock('../api');
    jest.resetModules();
  });

  test('espera a ready para enviar estado, reenvía eventos y reenvía todo en un segundo ready', () => {
    jest.resetModules();
    let frameProps;
    const sent = [];

    jest.doMock('../api', () => ({
      imageUrl: (url, size) => (url ? `${url}?size=${size}` : url),
    }));
    jest.doMock('../map/MapFrame', () => ({
      __esModule: true,
      default: function MockMapFrame(props) {
        frameProps = props;
        props.sendRef.current = (msg) => sent.push(msg);
        return null;
      },
    }));

    const LocalReact = require('react');
    const { createRoot: createLocalRoot } = require('test-renderer');
    const { setLanguage, lang } = require('../i18n');
    const MapView = require('../map/MapView').default;
    const prevLang = lang;
    setLanguage('es');

    try {
      const callbacks = {
        onSelectTour: jest.fn(),
        onSelectStop: jest.fn(),
        onMoved: jest.fn(),
        onAddStop: jest.fn(),
        onMoveStop: jest.fn(),
      };
      const tours = [
        {
          id: 't1',
          name: 'Centro',
          price: 15,
          durationMinutes: 90,
          latitude: 40.4,
          longitude: -3.7,
          capacity: 10,
          promoted: false,
          categories: [],
          imageUrls: ['https://cdn.ejemplo/foto.jpg'],
        },
      ];
      const stops = [{ name: 'Sol', latitude: 40.41, longitude: -3.70 }];
      const camera = { lat: 40.4, lon: -3.7, zoom: 12 };

      const root = createLocalRoot();
      roots.push({ root, actFn: LocalReact.act });
      LocalReact.act(() => {
        root.render(
          LocalReact.createElement(MapView, {
            tours,
            selectedTourId: 't1',
            stops,
            camera,
            editable: true,
            ...callbacks,
          }),
        );
      });

      expect(sent).toEqual([]);

      LocalReact.act(() => {
        frameProps.onMessage({ type: 'ready' });
      });

      const types = sent.map((m) => m.type);
      expect(types).toEqual(['theme', 'inset', 'tours', 'select', 'stops', 'camera']);
      expect(sent.find((m) => m.type === 'tours').tours[0]).toMatchObject({
        id: 't1',
        label: '15 €',
        photo: 'https://cdn.ejemplo/foto.jpg?size=mini',
      });
      expect(sent.find((m) => m.type === 'select')).toEqual({ type: 'select', id: 't1' });
      expect(sent.find((m) => m.type === 'stops').stops[0]).toMatchObject({ name: 'Sol', lat: 40.41, lon: -3.70 });
      expect(sent.find((m) => m.type === 'camera')).toEqual({ type: 'camera', ...camera });

      const movedEvent = { type: 'moved', level: 10, box: [1, 2, 3, 4], place: 'Madrid', front: null };
      LocalReact.act(() => {
        frameProps.onMessage({ type: 'tour', id: 't1' });
        frameProps.onMessage({ type: 'stop', index: 0 });
        frameProps.onMessage(movedEvent);
        frameProps.onMessage({ type: 'addStop', lat: 40.42, lon: -3.69, index: 1 });
        frameProps.onMessage({ type: 'moveStop', index: 0, lat: 40.43, lon: -3.68 });
      });

      expect(callbacks.onSelectTour).toHaveBeenCalledWith('t1');
      expect(callbacks.onSelectStop).toHaveBeenCalledWith(0);
      expect(callbacks.onMoved).toHaveBeenCalledWith(movedEvent);
      expect(callbacks.onAddStop).toHaveBeenCalledWith(40.42, -3.69, 1);
      expect(callbacks.onMoveStop).toHaveBeenCalledWith(0, 40.43, -3.68);

      sent.length = 0;
      LocalReact.act(() => {
        frameProps.onMessage({ type: 'ready' });
      });
      expect(sent.map((m) => m.type)).toEqual(['theme', 'inset', 'tours', 'select', 'stops', 'camera']);
    } finally {
      setLanguage(prevLang);
    }
  });
});
