import { onRequest } from '../_middleware';

function makeRequest(url, headers = {}, method = 'GET') {
  return {
    url,
    method,
    headers: new Headers(headers),
  };
}

describe('Cloudflare Pages SEO middleware', () => {
  const originalFetch = global.fetch;

  afterEach(() => {
    global.fetch = originalFetch;
    jest.restoreAllMocks();
  });

  test('rewrites /tour/* requests from preview bots to /share/tour/*', async () => {
    global.fetch = jest.fn().mockResolvedValue(
      new Response('<html><meta property="og:title" content="Ruta"/></html>', {
        status: 200,
        headers: { 'Content-Type': 'text/html; charset=utf-8' },
      }),
    );
    const next = jest.fn();

    const response = await onRequest({
      request: makeRequest('https://globalest.com/tour/abc-123?ref=wa', {
        'User-Agent': 'WhatsApp/2.23',
        'Accept-Language': 'ca-ES',
      }),
      env: { API_ORIGIN: 'https://api.globalest.com/' },
      next,
    });

    expect(global.fetch).toHaveBeenCalledWith(
      'https://api.globalest.com/share/tour/abc-123?ref=wa',
      expect.objectContaining({ method: 'GET' }),
    );
    expect(next).not.toHaveBeenCalled();
    expect(response.status).toBe(200);
    expect(response.headers.get('X-Content-Type-Options')).toBe('nosniff');
  });

  test('passes regular browser requests on /tour/* to next() with security headers', async () => {
    global.fetch = jest.fn();
    const next = jest.fn().mockResolvedValue(new Response('spa-html', { status: 200 }));

    const response = await onRequest({
      request: makeRequest('https://globalest.com/tour/abc-123', {
        'User-Agent': 'Mozilla/5.0 Chrome/130.0',
      }),
      env: { API_ORIGIN: 'https://api.globalest.com' },
      next,
    });

    expect(global.fetch).not.toHaveBeenCalled();
    expect(next).toHaveBeenCalledTimes(1);
    expect(response.headers.get('X-Frame-Options')).toBe('SAMEORIGIN');
    expect(response.headers.get('Referrer-Policy')).toBe('strict-origin-when-cross-origin');
    expect(response.headers.get('Permissions-Policy')).toBe('camera=(), microphone=(), geolocation=(self)');
  });

  test('proxies /robots.txt and /sitemap.xml to API_ORIGIN', async () => {
    global.fetch = jest.fn().mockResolvedValue(new Response('User-agent: *', { status: 200 }));
    const next = jest.fn();

    await onRequest({
      request: makeRequest('https://globalest.com/robots.txt'),
      env: { API_ORIGIN: 'https://api.globalest.com' },
      next,
    });
    await onRequest({
      request: makeRequest('https://globalest.com/sitemap.xml'),
      env: { API_ORIGIN: 'https://api.globalest.com' },
      next,
    });

    expect(global.fetch).toHaveBeenNthCalledWith(
      1,
      'https://api.globalest.com/robots.txt',
      expect.objectContaining({ method: 'GET' }),
    );
    expect(global.fetch).toHaveBeenNthCalledWith(
      2,
      'https://api.globalest.com/sitemap.xml',
      expect.objectContaining({ method: 'GET' }),
    );
    expect(next).not.toHaveBeenCalled();
  });

  test('falls back cleanly to next() when API_ORIGIN and EXPO_PUBLIC_API_URL are missing', async () => {
    global.fetch = jest.fn();
    const next = jest.fn().mockResolvedValue(new Response('ok', { status: 200 }));

    const response = await onRequest({
      request: makeRequest('https://globalest.com/tour/abc-123', {
        'User-Agent': 'WhatsApp/2.23',
      }),
      env: {},
      next,
    });

    expect(global.fetch).not.toHaveBeenCalled();
    expect(next).toHaveBeenCalledTimes(1);
    expect(response.status).toBe(200);
  });
});
