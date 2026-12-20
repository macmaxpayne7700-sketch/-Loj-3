import test from 'node:test';
import assert from 'node:assert/strict';
import { createRequestGate } from '../src/utils/requestGate.mjs';

test('admits requests up to the configured concurrent limit', () => {
  const gate = createRequestGate(2);
  const releaseA = gate.tryAcquire();
  const releaseB = gate.tryAcquire();
  assert.equal(typeof releaseA, 'function');
  assert.equal(typeof releaseB, 'function');
  assert.equal(gate.activeCount, 2);
  assert.equal(gate.tryAcquire(), null);
  releaseA();
  releaseB();
});

test('reopens capacity after a request releases its slot', () => {
  const gate = createRequestGate(1);
  const release = gate.tryAcquire();
  assert.equal(gate.tryAcquire(), null);
  release();
  const nextRelease = gate.tryAcquire();
  assert.equal(typeof nextRelease, 'function');
  nextRelease();
});

test('release is idempotent and cannot underflow the active count', () => {
  const gate = createRequestGate(1);
  const release = gate.tryAcquire();
  release();
  release();
  assert.equal(gate.activeCount, 0);
  const nextRelease = gate.tryAcquire();
  assert.equal(typeof nextRelease, 'function');
  nextRelease();
});

test('rejects invalid concurrency limits', () => {
  assert.throws(() => createRequestGate(0), RangeError);
  assert.throws(() => createRequestGate(1.5), RangeError);
});
