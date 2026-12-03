import test from 'node:test'
import assert from 'node:assert/strict'
import {readFileSync} from 'node:fs'
const app=readFileSync(new URL('../src/app/App.tsx',import.meta.url),'utf8')
const api=readFileSync(new URL('../src/features/policy/api/policies.ts',import.meta.url),'utf8')
const page=readFileSync(new URL('../src/pages/policy/PolicyCenterPage.tsx',import.meta.url),'utf8')

test('P09 has its own accessible navigation and route',()=>{
  assert.match(app,/if \(hash === '#policies'\) return 'policies'/)
  assert.match(app,/href: '#policies', available: true/)
  assert.match(app,/currentPage === 'policies' \? <PolicyCenterPage \/>/)
})
test('Policy API uses project-scoped authenticated requests and CSRF writes',()=>{
  assert.match(api,/\/projects\//)
  assert.match(api,/csrfHeader\(\)/)
  assert.match(api,/expectedVersion/)
  assert.match(api,/credentials:'same-origin'/)
  assert.doesNotMatch(api,/localStorage|mockProfiles/)
})
test('P09 UI communicates immutable versions and no Java analysis',()=>{
  assert.match(page,/P10 mới thực thi Java analyzer/)
  assert.match(page,/revision mới/)
  assert.match(page,/Lịch sử phiên bản/)
  assert.match(page,/aria-labelledby="policy-title"/)
})
