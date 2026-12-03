import test from 'node:test'
import assert from 'node:assert/strict'
import {readFileSync} from 'node:fs'
const app=readFileSync(new URL('../src/app/App.tsx',import.meta.url),'utf8')
const api=readFileSync(new URL('../src/features/plugins/api/plugins.ts',import.meta.url),'utf8')
const page=readFileSync(new URL('../src/pages/plugins/PluginCenterPage.tsx',import.meta.url),'utf8')

test('P08 route and menu are separate from P06 and P07',()=>{
  assert.match(app,/if \(hash === '#plugins'\) return 'plugins'/)
  assert.match(app,/href: '#plugins', available: true/)
  assert.match(app,/href: '#analysis', available: true/)
  assert.match(app,/href: '#explorer', available: true/)
  assert.match(app,/currentPage === 'plugins' \? <PluginCenterPage \/>/)
})
test('P08 API uses project-scoped authenticated requests and CSRF',()=>{
  assert.match(api,/\/projects\//)
  assert.match(api,/csrfHeader\(\)/)
  assert.match(api,/method:'POST'/)
  assert.doesNotMatch(api,/localStorage|mockRun/)
})
test('P08 screen is explicit about fail-closed execution and metadata only',()=>{
  assert.match(page,/Disabled by default/)
  assert.match(page,/SANDBOX|Sandbox|sandbox/)
  assert.match(page,/Không được cấp nội dung mã/)
  assert.match(page,/P07/)
  assert.match(page,/BLOCKED/)
  assert.match(page,/Chưa phân tích source/)
})
