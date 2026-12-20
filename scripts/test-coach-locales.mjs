import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';

const source = readFileSync(new URL('../server.ts', import.meta.url), 'utf8');

function typedMap(name) {
  const declaration = 'const ' + name + ': Record<TargetLang';
  const startAt = source.indexOf(declaration);
  assert.notEqual(startAt, -1, 'Missing typed language map: ' + name);
  const open = source.indexOf('{', startAt);
  assert.notEqual(open, -1, 'Missing map body: ' + name);
  const lineStart = source.lastIndexOf('\n', startAt) + 1;
  const indent = source.slice(lineStart, startAt).match(/^\s*/)?.[0] ?? '';
  const close = source.indexOf('\n' + indent + '};', open);
  assert.notEqual(close, -1, 'Unclosed language map: ' + name);
  return source.slice(open + 1, close);
}

test('Italian is an accepted backend Coach language', () => {
  assert.ok(source.includes("type TargetLang = 'fr' | 'tr' | 'ru' | 'zh' | 'de' | 'en' | 'it';"));
  assert.equal(source.split("['fr', 'tr', 'ru', 'zh', 'de', 'en', 'it']").length - 1, 4);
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
  ].forEach((name) => assert.ok(typedMap(name).includes('it:'), name + ' has no Italian entry'));
});

test('Italian response fallbacks are not replaced with French copy', () => {
  const tick = String.fromCharCode(96);
  assert.ok(source.includes('it: ' + tick + '$' + '{modeName} · Ruolo:'));
  assert.ok(source.includes('it: ' + tick + 'Formazione principale'));
  assert.ok(source.includes('robotComparisonUnavailableByLang[targetLang]'));
  assert.ok(source.includes('robotUnavailableByLang[targetLang]'));
  assert.ok(source.includes('ratioUnavailableByLang[targetLang]'));
});
