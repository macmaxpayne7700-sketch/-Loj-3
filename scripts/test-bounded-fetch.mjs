import test from 'node:test';
import assert from 'node:assert/strict';
import { fetchWithBodyLimit } from '../src/utils/boundedFetch.mjs';

function streamedResponse(chunks, headers = {}) {
  return new Response(new ReadableStream({
    start(controller) {
      for (const chunk of chunks) controller.enqueue(Buffer.from(chunk));
      controller.close();
    },
  }), { status: 200, headers });
}

test('bounded fetch accepts a body exactly at the byte limit', async () => {
  const result = await fetchWithBodyLimit('https://example.test', {}, 4, 1000,
    async () => streamedResponse(['ab', 'cd']));
  assert.equal(result.ok, true);
  assert.equal(result.text, 'abcd');
});

test('bounded fetch rejects a streamed body over the limit even without Content-Length', async () => {
  await assert.rejects(
    fetchWithBodyLimit('https://example.test', {}, 3, 1000,
      async () => streamedResponse(['ab', 'cd'])),
    /exceeds 3 bytes/
  );
});

test('bounded fetch rejects an oversized declared body before reading it', async () => {
  let bodyRead = false;
  const response = {
    ok: true,
    status: 200,
    headers: new Headers({ 'content-length': '9' }),
    body: {
      cancel: async () => {},
      getReader: () => {
        bodyRead = true;
        throw new Error('body should not be read');
      },
    },
  };
  await assert.rejects(
    fetchWithBodyLimit('https://example.test', {}, 8, 1000, async () => response),
    /exceeds 8 bytes/
  );
  assert.equal(bodyRead, false);
});

test('bounded fetch parses JSON only after the bounded body is collected', async () => {
  const result = await fetchWithBodyLimit('https://example.test', {}, 32, 1000,
    async () => streamedResponse(['{"ok":', 'true}']));
  assert.deepEqual(result.json(), { ok: true });
});

test('bounded fetch rejects invalid limits', async () => {
  await assert.rejects(fetchWithBodyLimit('https://example.test', {}, 0, 1000), /maxBytes/);
  await assert.rejects(fetchWithBodyLimit('https://example.test', {}, 10, 0), /timeoutMs/);
});
