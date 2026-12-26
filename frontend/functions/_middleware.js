// Qué es: middleware de Cloudflare Pages que replica las reglas de proxy SEO y cabeceras
// de seguridad de infra/caddy/Caddyfile cuando el frontend se publica fuera del VPS.
export const SEO_BOT_RE =
  /(bot|crawler|spider|whatsapp|telegrambot|twitterbot|facebookexternalhit|facebot|slackbot|discordbot|linkedinbot|embedly|pinterest|applebot)/i;

const SECURITY_HEADERS = {
  'X-Content-Type-Options': 'nosniff',
  'Referrer-Policy': 'strict-origin-when-cross-origin',
  'X-Frame-Options': 'SAMEORIGIN',
  'Permissions-Policy': 'camera=(), microphone=(), geolocation=(self)',
};

function withSecurityHeaders(response) {
  const headers = new Headers(response.headers);
  for (const [key, value] of Object.entries(SECURITY_HEADERS)) {
    if (!headers.has(key)) {
      headers.set(key, value);
    }
  }
  return new Response(response.body, {
    status: response.status,
    statusText: response.statusText,
    headers,
  });
}

function buildProxyHeaders(request) {
  const headers = new Headers();
  const userAgent = request.headers.get('User-Agent');
  const acceptLanguage = request.headers.get('Accept-Language');
  if (userAgent) headers.set('User-Agent', userAgent);
  if (acceptLanguage) headers.set('Accept-Language', acceptLanguage);
  return headers;
}

export async function onRequest(context) {
  const { request, env, next } = context;
  const apiOrigin = (env?.API_ORIGIN || env?.EXPO_PUBLIC_API_URL || '').replace(/\/+$/, '');
  const method = (request.method || 'GET').toUpperCase();

  if (apiOrigin && (method === 'GET' || method === 'HEAD')) {
    const url = new URL(request.url);
    const { pathname, search } = url;
    const userAgent = request.headers.get('User-Agent') || '';

    const isDirectBackendSeo =
      pathname === '/robots.txt' ||
      pathname === '/sitemap.xml' ||
      pathname.startsWith('/share/');
    const isTourBotPreview = pathname.startsWith('/tour/') && SEO_BOT_RE.test(userAgent);

    if (isDirectBackendSeo || isTourBotPreview) {
      const targetPath = isTourBotPreview ? `/share${pathname}` : pathname;
      try {
        const upstream = await fetch(`${apiOrigin}${targetPath}${search}`, {
          method,
          headers: buildProxyHeaders(request),
        });
        if (!(isTourBotPreview && upstream.status >= 500)) {
          return withSecurityHeaders(upstream);
        }
      } catch {
        // Si el backend no responde, servimos la SPA para no devolver un error roto al bot/usuario.
      }
    }
  }

  const response = await next();
  return withSecurityHeaders(response);
}
