const versionedBundle = /^\/(?:main|polyfills|styles|chunk)-[A-Z0-9]{8}\.(?:js|css)$/;

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (url.protocol === 'http:') {
      url.protocol = 'https:';
      return Response.redirect(url, 308);
    }

    const isApi = url.pathname === '/api' || url.pathname.startsWith('/api/');
    const response = isApi
      ? await forwardApi(request, url, env.GATEWAY_ORIGIN)
      : await env.ASSETS.fetch(request);

    const headers = new Headers(response.headers);
    headers.set('Strict-Transport-Security', 'max-age=31536000');
    const contentType = headers.get('Content-Type') ?? '';
    const isBundle = versionedBundle.test(url.pathname) && /(?:javascript|text\/css)/i.test(contentType);
    if (!isApi && response.ok && isBundle) {
      headers.set('Cache-Control', 'public, max-age=31536000, immutable');
    }
    return new Response(response.body, { status: response.status, headers });
  },
};

async function forwardApi(request, url, origin) {
  if (!url.pathname.startsWith('/api/v1/')) {
    return new Response(null, { status: 404, headers: { 'Cache-Control': 'no-store' } });
  }

  const upstream = new URL(origin);
  upstream.pathname = url.pathname;
  upstream.search = url.search;
  const headers = new Headers();
  for (const name of ['accept', 'authorization', 'content-type']) {
    const value = request.headers.get(name);
    if (value !== null) headers.set(name, value);
  }

  try {
    const result = await fetch(upstream, {
      method: request.method,
      headers,
      body: request.body,
      cache: 'no-store',
      redirect: 'manual',
    });
    const responseHeaders = new Headers(result.headers);
    responseHeaders.set('Cache-Control', 'private, no-store');
    return new Response(result.body, { status: result.status, headers: responseHeaders });
  } catch {
    return Response.json({ title: 'Gateway no disponible', status: 502 }, {
      status: 502,
      headers: { 'Cache-Control': 'private, no-store' },
    });
  }
}
