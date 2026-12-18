/**
 * Fetch an external response while bounding the bytes actually consumed.
 * Content-Length is only an early-rejection hint; the stream is always counted.
 */
export async function fetchWithBodyLimit(
  url,
  init = {},
  maxBytes,
  timeoutMs,
  fetchImpl = globalThis.fetch,
  allowedRedirectHosts = []
) {
  if (!Number.isSafeInteger(maxBytes) || maxBytes <= 0) {
    throw new TypeError('maxBytes must be a positive safe integer');
  }
  if (!Number.isSafeInteger(timeoutMs) || timeoutMs <= 0) {
    throw new TypeError('timeoutMs must be a positive safe integer');
  }
  if (typeof fetchImpl !== 'function') throw new TypeError('fetch implementation unavailable');

  const allowed = new Set(allowedRedirectHosts.map((host) => String(host).toLowerCase()));
  let currentUrl;
  try {
    currentUrl = new URL(url);
  } catch {
    throw new TypeError('External URL must be absolute');
  }
  // With no explicit cross-host list, redirects may stay on the original host only.
  if (allowed.size === 0) allowed.add(currentUrl.hostname.toLowerCase());
  const isAllowedUrl = (candidate) =>
    candidate.protocol === 'https:' &&
    !candidate.username &&
    !candidate.password &&
    (!candidate.port || candidate.port === '443') &&
    allowed.has(candidate.hostname.toLowerCase());
  if (!isAllowedUrl(currentUrl)) {
    throw new TypeError('External URL host is not allowed');
  }

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  let reader;
  try {
    let response;
    for (let redirectCount = 0; ; redirectCount += 1) {
      response = await fetchImpl(currentUrl, {
        ...init,
        redirect: 'manual',
        signal: controller.signal,
      });
      if (![301, 302, 303, 307, 308].includes(response.status)) break;
      const location = response.headers?.get?.('location');
      await response.body?.cancel?.().catch?.(() => {});
      if (!location || redirectCount >= 3) {
        throw new Error('External redirect is missing a location or exceeds the redirect limit');
      }
      const nextUrl = new URL(location, currentUrl);
      if (!isAllowedUrl(nextUrl)) {
        throw new TypeError('External redirect host is not allowed');
      }
      currentUrl = nextUrl;
    }
    const declaredLength = Number(response.headers?.get?.('content-length'));
    if (Number.isFinite(declaredLength) && declaredLength > maxBytes) {
      controller.abort();
      await response.body?.cancel?.().catch?.(() => {});
      throw new RangeError(`External response exceeds ${maxBytes} bytes`);
    }

    if (!response.body) {
      const buffer = Buffer.from(await response.arrayBuffer());
      if (buffer.byteLength > maxBytes) throw new RangeError(`External response exceeds ${maxBytes} bytes`);
      const text = buffer.toString('utf8');
      return {
        ok: response.ok,
        status: response.status,
        text,
        json: () => JSON.parse(text),
      };
    }

    reader = response.body.getReader();
    const chunks = [];
    let total = 0;
    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      total += value.byteLength;
      if (total > maxBytes) {
        controller.abort();
        await reader.cancel().catch(() => {});
        throw new RangeError(`External response exceeds ${maxBytes} bytes`);
      }
      chunks.push(Buffer.from(value));
    }
    const text = Buffer.concat(chunks, total).toString('utf8');
    return {
      ok: response.ok,
      status: response.status,
      text,
      json: () => JSON.parse(text),
    };
  } finally {
    if (reader) {
      try { reader.releaseLock(); } catch { /* stream already cancelled */ }
    }
    clearTimeout(timer);
  }
}
