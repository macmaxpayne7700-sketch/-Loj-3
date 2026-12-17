export const SHARED_CAPTURE_TTL_MS = 5 * 60 * 1000;
export const SHARED_CAPTURE_MAX_ENTRIES = 4;
export const SHARED_CAPTURE_MAX_BYTES = 32 * 1024 * 1024;
export const ANALYSIS_MAX_IMAGE_BYTES = 10 * 1024 * 1024;
const ALLOWED_IMAGE_MIME_TYPES = new Set(['image/png', 'image/jpeg', 'image/webp']);

export function cleanupRelay(relay, now = Date.now()) {
  for (const [token, entry] of relay.entries()) {
    if (now - entry.createdAt >= SHARED_CAPTURE_TTL_MS) relay.delete(token);
  }
}

function relayEncodedBytes(relay) {
  let total = 0;
  for (const entry of relay.values()) total += Buffer.byteLength(entry.base64, 'ascii');
  return total;
}

export function isValidImagePayload(imageBase64, mimeType) {
  if (typeof imageBase64 !== 'string' || imageBase64.length === 0 ||
      typeof mimeType !== 'string' || !ALLOWED_IMAGE_MIME_TYPES.has(mimeType.toLowerCase())) return false;
  if (imageBase64.length > Math.ceil(ANALYSIS_MAX_IMAGE_BYTES / 3) * 4 ||
      imageBase64.length % 4 !== 0) return false;
  // Buffer's decoder is permissive; a canonical round-trip rejects invalid
  // characters and malformed padding without a large-input regular expression.
  const decoded = Buffer.from(imageBase64, 'base64');
  return decoded.length > 0 && decoded.length <= ANALYSIS_MAX_IMAGE_BYTES &&
    decoded.toString('base64') === imageBase64;
}

export function storeSharedCapture(relay, token, entry, now = Date.now()) {
  cleanupRelay(relay, now);
  const bytes = Buffer.byteLength(entry.base64, 'ascii');
  if (bytes <= 0 || bytes > SHARED_CAPTURE_MAX_BYTES ||
      relay.size >= SHARED_CAPTURE_MAX_ENTRIES ||
      relayEncodedBytes(relay) + bytes > SHARED_CAPTURE_MAX_BYTES) return false;
  relay.set(token, entry);
  return true;
}
