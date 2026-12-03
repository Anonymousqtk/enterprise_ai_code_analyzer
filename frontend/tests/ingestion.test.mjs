import test from 'node:test'
import assert from 'node:assert/strict'
import {readFileSync} from 'node:fs'
const api=readFileSync(new URL('../src/features/ingestion/api/sources.ts',import.meta.url),'utf8')
const page=readFileSync(new URL('../src/pages/analysis/NewAnalysisPage.tsx',import.meta.url),'utf8')
const app=readFileSync(new URL('../src/app/App.tsx',import.meta.url),'utf8')
test('P06 route is handled both on initial load and hashchange',()=>{
  assert.match(app,/hash === '#analysis'\) return 'analysis'/)
  assert.match(app,/NewAnalysisPage/)
  assert.match(app,/pageFromHash\(window\.location\.hash\)/)
})
test('P06 sends real multipart and JSON input with CSRF',()=>{
  assert.match(api,/new FormData\(\)/)
  assert.match(api,/form\.set\('file',file\)/)
  assert.match(api,/csrfHeader\(\)/)
  assert.match(api,/\/snippet/)
  assert.match(api,/\/github/)
  assert.doesNotMatch(api,/mockSnapshot|localStorage/)
})
test('P06 screen accurately marks quarantine and scopes resources',()=>{
  assert.match(page,/QUARANTINED|quarantined/)
  assert.match(page,/source\.snapshots/)
  assert.match(page,/isUuid\(org\)/)
  assert.match(page,/isUuid\(project\)/)
  assert.match(page,/Chưa chạy phân tích mã/)
})

test('Code Analysis sidebar opens P06 New Analysis, not unsupported roadmap',()=>{
  assert.match(app, /label: 'Code Analysis', icon: 'scan', href: '#analysis', available: true/)
  assert.doesNotMatch(app, /label: 'Code Analysis'[^\n]*#roadmap/)
  assert.match(app, /currentPage === 'analysis' \? <NewAnalysisPage \/>/)
})

test('ZIP 400 errors expose safe backend validation detail instead of a generic warning',()=>{
  assert.match(api,/response\.status===400/)
  assert.match(api,/\x27detail\x27 in payload/)
  assert.match(api,/typeof value===\x27string\x27 && value\.length<=240/)
  assert.match(api,/Đầu vào bị từ chối:/)
})

test('P06 frontend enforces the new bounded 20 MiB intake cap',()=>{
  assert.match(page,/file\.size>20971520/)
  assert.match(page,/tối đa 20 MiB/)
  assert.match(api,/giới hạn 20 MiB/)
})
