import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';

const source = readFileSync(new URL('../server.ts', import.meta.url), 'utf8');

function typedMap(name) {
  const declaration = `const ${name}: Record<TargetLang`;
  const startAt = source.indexOf(declaration);
  assert.notEqual(startAt, -1, `Missing typed language map: ${name}`);
  const open = source.indexOf('{', startAt);
  assert.notEqual(open, -1, `Missing map body: ${name}`);
  const lineStart = source.lastIndexOf('\\n', startAt) + 1;
  const indent = source.slice(lineStart, startAt).match(/^\\s*/)?.[0] ?? '';
  const close = source.indexOf(`\\n${indent}};`, open);
  assert.notEqual(close, -1, `Unclosed language map: ${name}`);
  return source.slice(open + 1, close);
}

test('Italian is an accepted backend Coach language', () => {
  assert.match(source, /type TargetLang = [^;]*'it'/);
  assert.equal((source.match(/\\['fr', 'tr', 'ru', 'zh', 'de', 'en', 'it'\\]/g) ?? []).length, 4);
});

test('all typed Coach language maps provide Italian', () => {
  [
    'langPrefixMap',
    'modeNamesByLang',
    'ratioNotValidatedByLang',
    'turmoilRatioNoticeByLang',
    'validatedRatioTextByLang',
    'compTextByLang',
    'synthPrefix',
    'recommendationTextByLang',
    'recommendationReasonsByLang',
    'recommendationHeroLabelByLang',
    'robotUnavailableByLang',
    'robotComparisonUnavailableByLang',
    'ratioUnavailableByLang',
    'map',
  ].forEach((name) => assert.match(typedMap(name), /\\bit\\s*:/, `${name} has no Italian entry`));
});

test('Italian response fallbacks are not replaced with French copy', () => {
  assert.match(source, /it: `\\$\\{modeName\\} · Ruolo:/);
  assert.match(source, /it: `Formazione principale/);
  assert.match(source, /robotComparisonUnavailableByLang\\[targetLang\\]/);
  assert.match(source, /robotUnavailableByLang\\[targetLang\\]/);
  assert.match(source, /ratioUnavailableByLang\\[targetLang\\]/);
});
