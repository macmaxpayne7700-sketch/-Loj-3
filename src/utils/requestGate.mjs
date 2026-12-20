/**
 * Per-process admission gate for expensive provider requests.
 * This is deliberately not a distributed quota or billing limiter.
 */
export function createRequestGate(maxConcurrent) {
  if (!Number.isSafeInteger(maxConcurrent) || maxConcurrent < 1) {
    throw new RangeError('maxConcurrent must be a positive safe integer');
  }

  let active = 0;
  return {
    tryAcquire() {
      if (active >= maxConcurrent) return null;
      active += 1;
      let released = false;
      return () => {
        if (released) return;
        released = true;
        active -= 1;
      };
    },
    get activeCount() {
      return active;
    },
  };
}
