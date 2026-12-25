import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { test } from 'node:test';

// main requires only the job ci-passed, so a check that is missing from its list would not stop a merge
test('ci-passed waits for every other job of ci', () => {
  const ci = readFileSync('.github/workflows/ci.yml', 'utf8').replaceAll('\r\n', '\n');
  const jobs = [...ci.slice(ci.indexOf('\njobs:\n')).matchAll(/^ {2}([a-z][a-z0-9_-]*):$/gm)].map((m) => m[1]);
  const gate = ci.slice(ci.indexOf('\n  ci-passed:\n'));
  const needs = /^ {4}needs: \[([^\]]+)\]$/m.exec(gate)[1].split(',').map((s) => s.trim());
  assert.deepEqual(needs.sort(), jobs.filter((j) => j !== 'ci-passed').sort());
});
