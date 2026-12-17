import test from 'node:test';
import assert from 'node:assert/strict';
import {
  ANALYSIS_MAX_IMAGE_BYTES,
  SHARED_CAPTURE_MAX_BYTES,
  SHARED_CAPTURE_MAX_ENTRIES,
  SHARED_CAPTURE_TTL_MS,
  cleanupRelay,
  isValidImagePayload,
  storeSharedCapture,
} from '../src/utils/shareRelay.mjs';

function entry(base64, createdAt = 1_000) {
  return { mimeType: 'image/png', base64, fileName: 'capture.png', createdAt };
}

test('relay rejects entries after its maximum count', () => {
  const relay = new Map();
  for (let i = 0; i < SHARED_CAPTURE_MAX_ENTRIES; i++) {
    assert.equal(storeSharedCapture(relay, String(i), entry('YQ=='), 1_000), true);
  }
  assert.equal(storeSharedCapture(relay, 'overflow', entry('Yg=='), 1_000), false);
  assert.equal(relay.size, SHARED_CAPTURE_MAX_ENTRIES);
});

test('relay rejects entries exceeding aggregate encoded byte budget', () => {
  const relay = new Map();
  const almostFull = 'a'.repeat(SHARED_CAPTURE_MAX_BYTES - 3);
  relay.set('existing', entry(almostFull));
  assert.equal(storeSharedCapture(relay, 'overflow', entry('YQ=='), 1_000), false);
  assert.equal(relay.size, 1);
});

test('expired entries are removed before checking capacity', () => {
  const relay = new Map([['expired', entry('YQ==', 1_000)]]);
  const now = 1_000 + SHARED_CAPTURE_TTL_MS;
  cleanupRelay(relay, now);
  assert.equal(relay.size, 0);
  assert.equal(storeSharedCapture(relay, 'fresh', entry('Yg==', now), now), true);
});

test('image validation accepts canonical supported image payloads', () => {
  assert.equal(isValidImagePayload(Buffer.from('png').toString('base64'), 'image/png'), true);
  assert.equal(isValidImagePayload(Buffer.from('jpeg').toString('base64'), 'image/jpeg'), true);
  assert.equal(isValidImagePayload(Buffer.from('webp').toString('base64'), 'image/webp'), true);
});

test('image validation rejects invalid base64, unsupported MIME and oversized images', () => {
  assert.equal(isValidImagePayload('%%%=', 'image/png'), false);
  assert.equal(isValidImagePayload('YQ==', 'text/html'), false);
  assert.equal(isValidImagePayload('YQ', 'image/png'), false);
  const oversized = Buffer.alloc(ANALYSIS_MAX_IMAGE_BYTES + 1).toString('base64');
  assert.equal(isValidImagePayload(oversized, 'image/png'), false);
});

test('relay budget is measured in encoded bytes and never exceeds its cap', () => {
  const relay = new Map();
  const payload = 'a'.repeat(SHARED_CAPTURE_MAX_BYTES + 1);
  assert.equal(storeSharedCapture(relay, 'too-large', entry(payload), 1_000), false);
  assert.equal(relay.size, 0);
});
