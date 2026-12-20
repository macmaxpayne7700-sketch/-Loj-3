import test from 'node:test';
import assert from 'node:assert/strict';
import { createRequestBudget, readPositiveBudgetLimit } from '../src/utils/requestBudget.mjs';

test('admits requests until the hourly limit then returns a retry delay', () => {
  let now = 1_000_000;
  const budget = createRequestBudget({ hourlyLimit: 2, dailyLimit: 5, now: () => now });
  assert.equal(budget.tryConsume().allowed, true);
  assert.equal(budget.tryConsume().allowed, true);
  const blocked = budget.tryConsume();
  assert.equal(blocked.allowed, false);
  assert.equal(blocked.window, 'hour');
  assert.equal(blocked.retryAfterSeconds, 3600);
  now += 60 * 60 * 1000;
  assert.equal(budget.tryConsume().allowed, true);
});

test('enforces the daily limit even when hourly capacity remains', () => {
  let now = 5_000_000;
  const budget = createRequestBudget({ hourlyLimit: 2, dailyLimit: 3, now: () => now });
  budget.tryConsume();
  budget.tryConsume();
  now += 60 * 60 * 1000;
  budget.tryConsume();
  const blocked = budget.tryConsume();
  assert.equal(blocked.allowed, false);
  assert.equal(blocked.window, 'day');
  assert.equal(blocked.retryAfterSeconds, 23 * 60 * 60);
  now += 23 * 60 * 60 * 1000;
  assert.equal(budget.tryConsume().allowed, true);
});

test('uses the longest wait when hourly and daily windows are both exhausted', () => {
  let now = 10_000_000;
  const budget = createRequestBudget({ hourlyLimit: 1, dailyLimit: 1, now: () => now });
  budget.tryConsume();
  now += 60 * 60 * 1000;
  const blocked = budget.tryConsume();
  assert.equal(blocked.allowed, false);
  assert.equal(blocked.retryAfterSeconds, 23 * 60 * 60);
});

test('prunes entries outside the rolling day and reports usage', () => {
  let now = 20_000_000;
  const budget = createRequestBudget({ hourlyLimit: 2, dailyLimit: 3, now: () => now });
  budget.tryConsume();
  now += 25 * 60 * 60 * 1000;
  assert.deepEqual(budget.usage, { hourly: 0, daily: 0 });
});

test('validates limits and safely parses environment overrides', () => {
  assert.throws(() => createRequestBudget({ hourlyLimit: 0 }), RangeError);
  assert.throws(() => createRequestBudget({ hourlyLimit: 5, dailyLimit: 4 }), RangeError);
  assert.equal(readPositiveBudgetLimit('45', 60), 45);
  assert.equal(readPositiveBudgetLimit('0', 60), 60);
  assert.equal(readPositiveBudgetLimit('999999', 60), 60);
  assert.equal(readPositiveBudgetLimit('abc', 60), 60);
});
