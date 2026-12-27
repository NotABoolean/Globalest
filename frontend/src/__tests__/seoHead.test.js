import React, { act } from 'react';
import { Platform } from 'react-native';
import { createRoot } from 'test-renderer';
import SeoHead from '../seo/SeoHead';

jest.mock('expo-router/head', () => ({
  __esModule: true,
  default: ({ children }) => children,
}));

let prevActEnv;
let originalOS;
let roots;

beforeEach(() => {
  prevActEnv = globalThis.IS_REACT_ACT_ENVIRONMENT;
  globalThis.IS_REACT_ACT_ENVIRONMENT = true;
  originalOS = Platform.OS;
  roots = [];
});

afterEach(() => {
  for (const root of roots) {
    act(() => {
      root.unmount();
    });
  }
  Platform.OS = originalOS;
  globalThis.IS_REACT_ACT_ENVIRONMENT = prevActEnv;
});

function renderHead(props) {
  const root = createRoot();
  roots.push(root);
  act(() => {
    root.render(React.createElement(SeoHead, props));
  });
  return root.container;
}

function collectText(node) {
  if (typeof node === 'string') return node;
  return node.children.map(collectText).join('');
}

test('en móvil (ios y android) no renderiza nada', () => {
  for (const os of ['ios', 'android']) {
    Platform.OS = os;
    const container = renderHead({ title: 'Madrid', noIndex: true });
    expect(container.children).toEqual([]);
  }
});

test('en web construye el título y solo añade robots noindex cuando noIndex es true', () => {
  Platform.OS = 'web';

  const indexed = renderHead({ title: 'Ruta por Toledo' });
  const titleNode = indexed.queryAll((n) => n.type === 'title')[0];
  expect(collectText(titleNode)).toBe('Ruta por Toledo — Globalest');
  expect(indexed.queryAll((n) => n.type === 'meta' && n.props.name === 'robots')).toHaveLength(0);

  const hidden = renderHead({ title: 'Privado', noIndex: true });
  const robots = hidden.queryAll((n) => n.type === 'meta' && n.props.name === 'robots')[0];
  expect(robots.props.content).toBe('noindex, nofollow');
});

test('en web acepta imágenes http(s) y descarta esquemas peligrosos', () => {
  Platform.OS = 'web';

  const safe = renderHead({ title: 'Tour', image: 'https://cdn.ejemplo/foto.jpg' });
  expect(safe.queryAll((n) => n.type === 'meta' && n.props.property === 'og:image')[0].props.content).toBe(
    'https://cdn.ejemplo/foto.jpg',
  );
  expect(safe.queryAll((n) => n.type === 'meta' && n.props.name === 'twitter:card')[0].props.content).toBe(
    'summary_large_image',
  );

  for (const badImage of ['javascript:alert(1)', 'data:image/svg+xml,<svg/>']) {
    const unsafe = renderHead({ title: 'Tour', image: badImage });
    expect(unsafe.queryAll((n) => n.type === 'meta' && n.props.property === 'og:image')).toHaveLength(0);
    expect(unsafe.queryAll((n) => n.type === 'meta' && n.props.name === 'twitter:card')[0].props.content).toBe(
      'summary',
    );
  }
});

test('en web escapa < como \\u003c dentro de jsonLd', () => {
  Platform.OS = 'web';
  const container = renderHead({
    title: 'Tour',
    jsonLd: { name: '</script><script>alert(1)</script>' },
  });
  const script = container.queryAll((n) => n.type === 'script')[0];
  const raw = collectText(script);
  expect(raw).not.toContain('</script>');
  expect(raw).toContain('\\u003c/script>\\u003cscript>alert(1)\\u003c/script>');
});
