import test from 'node:test';
import assert from 'node:assert/strict';
import { getOrCreateInFlight } from '../src/utils/inFlightDeduplication.mjs';

test('shares the same pending operation for an identical key', async () => {
  const inFlight = new Map();
  let calls = 0;
  let resolveOperation;
  const factory = () => {
    calls += 1;
    return new Promise((resolve) => { resolveOperation = resolve; });
  };

  const first = getOrCreateInFlight(inFlight, 'same', factory);
  const second = getOrCreateInFlight(inFlight, 'same', factory);
  assert.equal(first, second);
  await Promise.resolve();
  assert.equal(calls, 1);

  resolveOperation('result');
  assert.equal(await first, 'result');
  assert.equal(await second, 'result');
  assert.equal(inFlight.size, 0);
});

test('does not deduplicate different keys', async () => {
  const inFlight = new Map();
  let calls = 0;
  const factory = async () => ++calls;

  const [first, second] = await Promise.all([
    getOrCreateInFlight(inFlight, 'a', factory),
    getOrCreateInFlight(inFlight, 'b', factory),
  ]);
  assert.equal(first, 1);
  assert.equal(second, 2);
  assert.equal(inFlight.size, 0);
});

test('removes a rejected operation so a later request can retry', async () => {
  const inFlight = new Map();
  let calls = 0;
  const failing = getOrCreateInFlight(inFlight, 'retry', async () => {
    calls += 1;
    throw new Error('temporary failure');
  });
  await assert.rejects(failing, /temporary failure/);
  await Promise.resolve();
  assert.equal(inFlight.size, 0);

  const recovered = await getOrCreateInFlight(inFlight, 'retry', async () => {
    calls += 1;
    return 'recovered';
  });
  assert.equal(recovered, 'recovered');
  assert.equal(calls, 2);
  assert.equal(inFlight.size, 0);
});

test('cleans up synchronously thrown factory errors', async () => {
  const inFlight = new Map();
  await assert.rejects(
    getOrCreateInFlight(inFlight, 'throw', () => { throw new Error('sync failure'); }),
    /sync failure/
  );
  await Promise.resolve();
  assert.equal(inFlight.size, 0);
});
