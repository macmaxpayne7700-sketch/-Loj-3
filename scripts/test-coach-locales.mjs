import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import test from 'node:test';

const source = readFileSync(new URL('../server.ts', import.meta.url), 'utf8');

function typedMap(name) {
  const declaration = new RegExp(`const ${name}: Record<TargetLang[^=]*= \\\{`);
  const match = declaration.exec(source);
  assert.ok(match, `Missing typed language map: ${name}`);
  const start = match.index + match[0].length;
  const indent = source.slice(source.lastIndexOf('\\n', match.index) + 1, match.index).match(/^\\s*/)?.[0] ?? '';
  const close = source.indexOf(`\\n${indent}};`, start);
  assert.notEqual(close, -1, `Unclosed language map: ${name}`);
  return source.slice(start, close);
}

test('Italian is an accepted backend Coach language', () => {
  assert.match(source, /type TargetLang = [^;]*'it'/);
  assert.equal((source.match(/\\['fr', 'tr', 'ru', 'zh', 'de', 'en', 'it'\\]/g) ?? []).length, 3);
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
  assert.match(source, /it: `\$\{modeName\} · Ruolo:/);
  assert.match(source, /it: `Formazione principale/);
  assert.match(source, /robotComparisonUnavailableByLang\[targetLang\]/);
  assert.match(source, /robotUnavailableByLang\[targetLang\]/);
  assert.match(source, /ratioUnavailableByLang\[targetLang\]/);
});
