import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'
const api = readFileSync(new URL('../src/features/catalog/api/catalog.ts', import.meta.url),'utf8')
const page = readFileSync(new URL('../src/pages/catalog/CatalogPage.tsx', import.meta.url),'utf8')
const shell = readFileSync(new URL('../src/app/App.tsx', import.meta.url),'utf8')

test('catalog API uses org scope, no browser-side role authority', () => {
  assert.match(api, /\/api\/v1\/organizations\//)
  assert.match(api, /encodeURIComponent\(org\)/)
  assert.doesNotMatch(api, /localStorage|sessionStorage|mockData/)
})
test('all write actions use shared CSRF and enforce version updates', () => {
  assert.match(api, /csrfHeader/)
  assert.match(api, /expectedVersion/)
  assert.match(api, /method: 'DELETE'/)
})
test('catalog page loads real data, offers blank and denied states', () => {
  assert.match(page, /api\.types\(org/)
  assert.match(page, /api\.items\(org/)
  assert.match(page, /Không thể truy cập danh mục/)
  assert.match(page, /Chưa có giá trị đang hoạt động/)
})
test('catalog navigation supports both initial and hashchange updates', () => {
  assert.match(shell, /hash === '#catalog'\) return 'catalog'/)
  assert.match(shell, /setCurrentPage\(pageFromHash\(window\.location\.hash\)\)/)
})
