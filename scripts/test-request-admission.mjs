import test from 'node:test';
import assert from 'node:assert/strict';
import { EventEmitter } from 'node:events';
import { createRequestGate } from '../src/utils/requestGate.mjs';
import { createRequestAdmissionMiddleware } from '../src/utils/requestAdmission.mjs';

function response() {
  const res = new EventEmitter();
  res.headers = {};
  res.setHeader = (key, value) => { res.headers[key] = value; };
  res.status = (code) => { res.statusCode = code; return res; };
  res.json = (body) => { res.body = body; return res; };
  return res;
}

test('admits requests while capacity is available and releases on finish', () => {
  const gate = createRequestGate(1);
  const middleware = createRequestAdmissionMiddleware(gate);
  const res = response();
  let nextCalls = 0;
  middleware({}, res, () => { nextCalls += 1; });
  assert.equal(nextCalls, 1);
  assert.equal(gate.activeCount, 1);
  res.emit('finish');
  assert.equal(gate.activeCount, 0);
});

test('rejects excess requests before body parsing', () => {
  const gate = createRequestGate(1);
  const middleware = createRequestAdmissionMiddleware(gate);
  const first = response();
  const second = response();
  let nextCalls = 0;
  middleware({}, first, () => { nextCalls += 1; });
  middleware({}, second, () => { nextCalls += 1; });
  assert.equal(nextCalls, 1);
  assert.equal(second.statusCode, 503);
  assert.equal(second.headers['Retry-After'], '5');
  assert.equal(second.body.code, 'API_BUSY');
  first.emit('finish');
});

test('releases only once when both close and finish fire', () => {
  const gate = createRequestGate(1);
  const middleware = createRequestAdmissionMiddleware(gate);
  const res = response();
  middleware({}, res, () => {});
  res.emit('close');
  res.emit('finish');
  assert.equal(gate.activeCount, 0);
});

test('releases the slot if downstream middleware throws synchronously', () => {
  const gate = createRequestGate(1);
  const middleware = createRequestAdmissionMiddleware(gate);
  assert.throws(() => middleware({}, response(), () => { throw new Error('boom'); }), /boom/);
  assert.equal(gate.activeCount, 0);
});
