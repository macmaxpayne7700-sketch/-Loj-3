/**
 * Fetch an external response while bounding the bytes actually consumed.
 * Content-Length is only an early-rejection hint; the stream is always counted.
 */
export async function fetchWithBodyLimit(
  url,
  init = {},
  maxBytes,
  timeoutMs,
  fetchImpl = globalThis.fetch
) {
  if (!Number.isSafeInteger(maxBytes) || maxBytes <= 0) {
    throw new TypeError('maxBytes must be a positive safe integer');
  }
  if (!Number.isSafeInteger(timeoutMs) || timeoutMs <= 0) {
    throw new TypeError('timeoutMs must be a positive safe integer');
  }
  if (typeof fetchImpl !== 'function') throw new TypeError('fetch implementation unavailable');

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  let reader;
  try {
    const response = await fetchImpl(url, { ...init, signal: controller.signal });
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
