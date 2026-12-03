import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const client = readFileSync(new URL('../src/features/iam/api/iam.ts', import.meta.url), 'utf8')
const page = readFileSync(new URL('../src/pages/iam/RolePermissionPage.tsx', import.meta.url), 'utf8')
const hook = readFileSync(new URL('../src/features/iam/hooks/useIam.ts', import.meta.url), 'utf8')
const shell = readFileSync(new URL('../src/app/App.tsx', import.meta.url), 'utf8')

test('IAM clients use real scoped endpoints, no fake role registry', () => {
  assert.match(client, /\/permissions\/matrix/)
  assert.match(client, /\/memberships/)
  assert.match(client, /encodeURIComponent\(org\)/)
  assert.doesNotMatch(client, /localStorage|sessionStorage|mockRole/)
})
test('grant/revoke both acquire CSRF and check HTTP errors', () => {
  assert.match(client, /const csrf = await csrfHeader\(\)/)
  assert.match(client, /method: 'POST'/)
  assert.match(client, /method: 'DELETE'/)
  assert.match(client, /if \(!response\.ok\) throw/)
})
test('role matrix is loaded from backend, shows denial and loading states', () => {
  assert.match(page, /state\.roles\.some/)
  assert.match(page, /Không thể truy cập ma trận/)
  assert.match(page, /Đang kiểm tra quyền/)
  assert.match(page, /role:assign/)
  assert.match(hook, /controller\.abort\(\)/)
  assert.match(shell, /RolePermissionPage/)
})

test('initial load and hashchange use the identical route resolver', () => {
  assert.match(shell, /function pageFromHash\(hash: string\)/)
  assert.match(shell, /hash === '#access'\) return 'access'/)
  assert.match(shell, /useState<Page>\(\(\) => pageFromHash\(window\.location\.hash\)\)/)
  assert.match(shell, /const update = \(\) => setCurrentPage\(pageFromHash\(window\.location\.hash\)\)/)
  assert.match(shell, /window\.addEventListener\('hashchange', update\)/)
  assert.match(shell, /window\.removeEventListener\('hashchange', update\)/)
  assert.match(shell, /currentPage === 'access' \? <RolePermissionPage \/>/)
})
