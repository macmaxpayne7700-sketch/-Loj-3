import test from 'node:test';
import assert from 'node:assert/strict';
import { mapWithConcurrencyLimit } from '../src/utils/asyncBatch.mjs';

test('preserves input order when tasks finish out of order', async () => {
  const result = await mapWithConcurrencyLimit([30, 10, 20], 3, async (value) => {
    await new Promise((resolve) => setTimeout(resolve, value));
    return value * 2;
  });
  assert.deepEqual(result, [60, 20, 40]);
});

test('never exceeds the requested number of active tasks', async () => {
  let active = 0;
  let maximum = 0;
  const result = await mapWithConcurrencyLimit([1, 2, 3, 4, 5, 6, 7], 2, async (value) => {
    active += 1;
    maximum = Math.max(maximum, active);
    await new Promise((resolve) => setTimeout(resolve, 2));
    active -= 1;
    return value;
  });
  assert.equal(maximum, 2);
  assert.deepEqual(result, [1, 2, 3, 4, 5, 6, 7]);
});

test('returns an empty result without starting workers', async () => {
  let called = false;
  const result = await mapWithConcurrencyLimit([], 3, () => { called = true; return 1; });
  assert.deepEqual(result, []);
  assert.equal(called, false);
});

test('rejects invalid concurrency limits', async () => {
  await assert.rejects(() => mapWithConcurrencyLimit([1], 0, (value) => value), RangeError);
  await assert.rejects(() => mapWithConcurrencyLimit([1], 1.5, (value) => value), RangeError);
});
