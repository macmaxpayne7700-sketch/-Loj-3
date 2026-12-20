/**
 * Shares one pending asynchronous operation for each key within this process.
 * Entries are removed on both fulfillment and rejection; results are not cached here.
 */
export function getOrCreateInFlight(inFlight, key, factory) {
  const existing = inFlight.get(key);
  if (existing) return existing;

  const pending = Promise.resolve().then(factory);
  inFlight.set(key, pending);

  const cleanup = () => {
    if (inFlight.get(key) === pending) inFlight.delete(key);
  };
  pending.then(cleanup, cleanup);

  return pending;
}
