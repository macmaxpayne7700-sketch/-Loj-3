/**
 * Map a list while preserving input order and bounding concurrent async work.
 * The limit applies within this invocation; it is not a distributed rate limiter.
 */
export async function mapWithConcurrencyLimit<T, R>(
  items: readonly T[],
  maxConcurrent: number,
  mapper: (item: T, index: number) => Promise<R> | R
): Promise<R[]> {
  if (!Array.isArray(items)) throw new TypeError('items must be an array');
  if (!Number.isSafeInteger(maxConcurrent) || maxConcurrent < 1) {
    throw new RangeError('maxConcurrent must be a positive safe integer');
  }

  const results = new Array<R>(items.length);
  let nextIndex = 0;
  const worker = async (): Promise<void> => {
    while (true) {
      const index = nextIndex++;
      if (index >= items.length) return;
      results[index] = await mapper(items[index], index);
    }
  };

  const workerCount = Math.min(maxConcurrent, items.length);
  await Promise.all(Array.from({ length: workerCount }, () => worker()));
  return results;
}
