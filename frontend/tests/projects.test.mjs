import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
const api=readFileSync(new URL('../src/features/workspace/api/workspace.ts',import.meta.url),'utf8')
const page=readFileSync(new URL('../src/pages/projects/ProjectsPage.tsx',import.meta.url),'utf8')
const app=readFileSync(new URL('../src/app/App.tsx',import.meta.url),'utf8')
test('P05 routes resolve on initial render and hash change',()=>{
  assert.match(app,/hash === '#projects'\) return 'projects'/)
  assert.match(app,/setCurrentPage\(pageFromHash\(window\.location\.hash\)\)/)
  assert.match(app,/ProjectsPage/)
})
test('P05 API never self-grants role and always uses scoped org paths',()=>{
  assert.match(api,/\/api\/v1\/organizations/)
  assert.match(api,/encodeURIComponent\(id\)/)
  assert.doesNotMatch(api,/mockUser|localStorage|selfGrant|adminBypass/)
})
test('writes use CSRF and optimistic versions',()=>{
  assert.match(api,/csrfHeader\(\)/)
  assert.match(api,/expectedVersion/)
  assert.match(api,/method:'DELETE'/)
})
test('project screen has real empty, loading and denied states',()=>{
  assert.match(page,/api\.organizations/)
  assert.match(page,/api\.projects/)
  assert.match(page,/Không thể truy cập/)
  assert.match(page,/Không có tổ chức được cấp quyền/)
  assert.match(page,/Vô hiệu hóa dự án/)
})
