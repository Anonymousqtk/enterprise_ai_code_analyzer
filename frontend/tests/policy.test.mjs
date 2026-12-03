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

test('P09 ignores aborted project lookups and keeps saved profile selected',()=>{
  assert.match(page,/if\(!controller\.signal\.aborted\)setProjectError/)
  assert.match(page,/setProfiles\(current=>/)
  assert.match(page,/setSelected\(result\.id\)/)
  assert.doesNotMatch(page,/setRefresh\(value=>value\+1\)/)
})
test('P09 organization recovery exposes the actual Workspace API error',()=>{
  assert.match(page,/setOrgError\(error instanceof Error/)
  assert.match(page,/Thử tải lại tổ chức/)
  assert.match(page,/if\(!controller\.signal\.aborted\)setOrgError/)
})

test('P09 create policy form validates names and rule catalog before writing',()=>{
  assert.match(page,/trimmedName/)
  assert.match(page,/choices\.length!==rules\.length/)
  assert.match(page,/Java Quality \(v2\)/)
  assert.match(page,/Danh mục quy tắc chưa đầy đủ/)
})
test('P09 shows actionable HTTP 400 and backend problem details',()=>{
  assert.match(api,/response\.status===400/)
  assert.match(api,/problem\.detail/)
  assert.match(api,/Kiểm tra tên và cấu hình/)
})
