/**
 * PNI-HCE Cloudflare Worker — criterio 10
 *
 * Rutas:
 *   pnihce.online / www.pnihce.online  → SPA Angular + proxy /api/v1/* a Gateway
 *   api.pnihce.online                  → proxy transparente a Gateway Azure
 *   auth.pnihce.online                 → proxy a Keycloak Azure con cabeceras proxy
 *
 * Variables de entorno (vars en wrangler.toml, sin secretos en repo):
 *   GATEWAY_ORIGIN   — URL base del Gateway de Azure Container Apps
 *   KEYCLOAK_ORIGIN  — URL base de Keycloak en Azure Container Apps
 */

const versionedBundle = /^\/(?:main|polyfills|styles|chunk)-[A-Z0-9]{8}\.(?:js|css)$/;

// Cabeceras de salto que nunca se reenvían
const HOP_BY_HOP = new Set([
  'connection', 'keep-alive', 'proxy-authenticate', 'proxy-authorization',
  'te', 'trailers', 'transfer-encoding', 'upgrade',
]);

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    // Siempre HTTPS
    if (url.protocol === 'http:') {
      url.protocol = 'https:';
      return Response.redirect(url.toString(), 308);
    }

    const host = url.hostname;

    // ── api.pnihce.online ─────────────────────────────────────────────────────
    if (host === 'api.pnihce.online') {
      return proxyGateway(request, url, env.GATEWAY_ORIGIN, /*allPaths=*/true);
    }

    // ── auth.pnihce.online ────────────────────────────────────────────────────
    if (host === 'auth.pnihce.online') {
      return proxyKeycloak(request, url, env.KEYCLOAK_ORIGIN);
    }

    // ── pnihce.online / www.pnihce.online / workers.dev ──────────────────────
    const isApi = url.pathname === '/api' || url.pathname.startsWith('/api/');
    const response = isApi
      ? await proxyGateway(request, url, env.GATEWAY_ORIGIN, /*allPaths=*/false)
      : await env.ASSETS.fetch(request);

    const headers = new Headers(response.headers);
    headers.set('Strict-Transport-Security', 'max-age=63072000; includeSubDomains; preload');
    headers.set('X-Content-Type-Options', 'nosniff');
    headers.set('X-Frame-Options', 'SAMEORIGIN');
    headers.set('Referrer-Policy', 'strict-origin-when-cross-origin');

    const ct = headers.get('Content-Type') ?? '';
    const isBundle = versionedBundle.test(url.pathname) && /(?:javascript|text\/css)/i.test(ct);
    if (!isApi && response.ok && isBundle) {
      headers.set('Cache-Control', 'public, max-age=31536000, immutable');
    } else if (!isApi && response.ok && ct.includes('text/html')) {
      headers.set('Cache-Control', 'no-cache, must-revalidate');
    } else if (url.pathname.startsWith('/assets/')) {
      // Imágenes y fuentes bajo /assets/ también son inmutables si tienen hash
      if (response.ok) headers.set('Cache-Control', 'public, max-age=31536000, immutable');
    }

    return new Response(response.body, { status: response.status, headers });
  },
};

// ── Gateway proxy ─────────────────────────────────────────────────────────────

async function proxyGateway(request, url, origin, allPaths) {
  if (!origin) {
    return Response.json({ title: 'Gateway no configurado', status: 503 }, { status: 503 });
  }
  if (!allPaths && !url.pathname.startsWith('/api/v1/')) {
    return new Response(null, { status: 404, headers: { 'Cache-Control': 'no-store' } });
  }

  const upstream = new URL(origin);
  upstream.pathname = url.pathname;
  upstream.search = url.search;

  const headers = new Headers();
  for (const name of ['authorization', 'content-type', 'accept', 'x-request-id']) {
    const v = request.headers.get(name);
    if (v !== null) headers.set(name, v);
  }
  headers.set('X-Forwarded-For', request.headers.get('CF-Connecting-IP') ?? '');
  headers.set('X-Forwarded-Proto', 'https');

  try {
    const result = await fetch(upstream, {
      method: request.method,
      headers,
      body: hasBody(request.method) ? request.body : null,
      cache: 'no-store',
      redirect: 'manual',
    });
    const rh = new Headers(result.headers);
    rh.set('Cache-Control', 'private, no-store');
    return new Response(result.body, { status: result.status, headers: rh });
  } catch {
    return Response.json({ title: 'Gateway no disponible', status: 502 }, {
      status: 502,
      headers: { 'Cache-Control': 'private, no-store' },
    });
  }
}

// ── Keycloak proxy ────────────────────────────────────────────────────────────
// Preserva Host, X-Forwarded-Host y X-Forwarded-Proto para que Keycloak
// (con KC_PROXY_HEADERS=xforwarded) genere URLs con auth.pnihce.online.

async function proxyKeycloak(request, url, keycloakOrigin) {
  if (!keycloakOrigin) {
    return Response.json({ title: 'Keycloak no configurado', status: 503 }, { status: 503 });
  }

  const kcBase = new URL(keycloakOrigin);
  const upstream = new URL(keycloakOrigin);
  upstream.pathname = url.pathname;
  upstream.search = url.search;

  // Reenviar todas las cabeceras excepto hop-by-hop
  const headers = new Headers();
  for (const [name, value] of request.headers.entries()) {
    if (!HOP_BY_HOP.has(name.toLowerCase())) headers.set(name, value);
  }
  // Cabeceras de proxy para que Keycloak genere URLs correctas
  headers.set('Host', kcBase.hostname);
  headers.set('X-Forwarded-Host', url.hostname); // auth.pnihce.online
  headers.set('X-Forwarded-Proto', 'https');
  headers.set('X-Forwarded-For', request.headers.get('CF-Connecting-IP') ?? '');

  try {
    const result = await fetch(upstream, {
      method: request.method,
      headers,
      body: hasBody(request.method) ? request.body : null,
      redirect: 'manual',
    });

    const rh = new Headers(result.headers);
    rh.set('Cache-Control', 'private, no-store');

    // Reescribir Location si Keycloak genera URLs con su hostname interno
    const location = result.headers.get('Location');
    if (location) {
      rh.set('Location', location.replace(kcBase.origin, `https://${url.hostname}`));
    }

    return new Response(result.body, { status: result.status, headers: rh });
  } catch {
    return Response.json({ title: 'Keycloak no disponible', status: 502 }, {
      status: 502,
      headers: { 'Cache-Control': 'private, no-store' },
    });
  }
}

function hasBody(method) {
  return !['GET', 'HEAD', 'DELETE', 'OPTIONS'].includes(method.toUpperCase());
}
