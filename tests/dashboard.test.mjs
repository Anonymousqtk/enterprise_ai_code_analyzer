import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const snapshot = JSON.parse(fs.readFileSync(path.join(root,'p00/snapshot.json'),'utf8'));
const html = fs.readFileSync(path.join(root,'p00/index.html'),'utf8');
const js = fs.readFileSync(path.join(root,'p00/app.js'),'utf8');

test('P00 snapshot accurately labels non-product phase', () => {
  assert.equal(snapshot.schemaVersion,1);
  assert.equal(snapshot.phase,'P00');
  assert.equal(snapshot.implementedProduct,false);
  assert.ok(snapshot.deliverables.some(x=>x.id==='UI' && x.status==='implemented'));
  assert.ok(snapshot.deliverables.some(x=>x.status==='approval'));
});

test('dashboard includes accessible landmarks, filter and handover command', () => {
  for (const id of ['main','deliverable-filter','deliverable-rows','check-list','decision-list','copy-command']) {
    assert.ok(html.includes('id="'+id+'"'),id);
  }
  assert.match(html,/class="skip-link"/);
  assert.match(html,/<main\b/);
  assert.match(html,/python scripts\/ai\/state\.py resume/);
});

test('read-only client does not execute source, insert HTML from data or embed GitHub tokens', () => {
  assert.ok(js.includes('textContent'));
  assert.ok(js.includes('replaceChildren'));
  assert.doesNotMatch(js,/innerHTML\s*=/);
  assert.doesNotMatch(js,/eval\s*\(/);
  assert.doesNotMatch(js,/Authorization\s*:/);
});

test('every dashboard evidence link resolves inside repository', () => {
  for (const item of snapshot.deliverables) {
    assert.ok(['implemented','pending','approval'].includes(item.status));
    assert.ok(fs.existsSync(path.resolve(root,'p00',item.evidence)),item.id);
  }
});
