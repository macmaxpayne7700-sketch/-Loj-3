/**
 * Per-process rolling budget for billable Gemini attempts.
 * This is a protective ceiling, not a distributed quota: each server instance
 * maintains its own counters and resets when that process restarts.
 */
const HOUR_MS = 60 * 60 * 1000;
const DAY_MS = 24 * HOUR_MS;

export function createRequestBudget({
  hourlyLimit = 60,
  dailyLimit = 300,
  now = Date.now,
} = {}) {
  if (!Number.isSafeInteger(hourlyLimit) || hourlyLimit < 1 ||
      !Number.isSafeInteger(dailyLimit) || dailyLimit < hourlyLimit) {
    throw new RangeError('Request budget limits must be positive integers and dailyLimit must be >= hourlyLimit');
  }

  const timestamps = [];

  function prune(currentTime) {
    const oldestAllowed = currentTime - DAY_MS;
    while (timestamps.length > 0 && timestamps[0] <= oldestAllowed) {
      timestamps.shift();
    }
  }

  return {
    tryConsume() {
      const currentTime = now();
      prune(currentTime);

      const hourly = timestamps.filter((timestamp) => timestamp > currentTime - HOUR_MS);
      const daily = timestamps.length;
      if (hourly.length >= hourlyLimit || daily >= dailyLimit) {
        const hourlyRetry = hourly.length >= hourlyLimit
          ? Math.max(1, Math.ceil((hourly[0] + HOUR_MS - currentTime) / 1000))
          : 0;
        const dailyRetry = daily >= dailyLimit
          ? Math.max(1, Math.ceil((timestamps[0] + DAY_MS - currentTime) / 1000))
          : 0;
        return {
          allowed: false,
          retryAfterSeconds: Math.max(hourlyRetry, dailyRetry),
          window: dailyRetry >= hourlyRetry ? 'day' : 'hour',
        };
      }

      timestamps.push(currentTime);
      return { allowed: true, remainingHourly: hourlyLimit - hourly.length - 1, remainingDaily: dailyLimit - daily - 1 };
    },
    get usage() {
      const currentTime = now();
      prune(currentTime);
      return {
        hourly: timestamps.filter((timestamp) => timestamp > currentTime - HOUR_MS).length,
        daily: timestamps.length,
      };
    },
  };
}

export function readPositiveBudgetLimit(value, fallback, maximum = 10000) {
  if (typeof value !== 'string' || !/^\\d+$/.test(value.trim())) return fallback;
  const parsed = Number(value);
  return Number.isSafeInteger(parsed) && parsed >= 1 && parsed <= maximum ? parsed : fallback;
}
