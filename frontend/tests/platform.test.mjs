import { readFileSync } from 'node:fs'
import { test } from 'node:test'
import assert from 'node:assert/strict'

const source = readFileSync(new URL('../src/shared/api/platform.ts', import.meta.url), 'utf8')
const page = readFileSync(new URL('../src/pages/dashboard/DashboardPage.tsx', import.meta.url), 'utf8')
const hook = readFileSync(new URL('../src/features/platform/hooks/usePlatformStatus.ts', import.meta.url), 'utf8')

test('API client uses a real same-origin backend endpoint', () => {
  assert.match(source, /fetch\('\/api\/v1\/platform\/status'/)
  assert.match(source, /response\.ok/)
  assert.match(source, /isPlatformStatus\(value\)/)
})

test('dashboard never claims scanner or security are live', () => {
  assert.match(page, /Not ready/)
  assert.match(page, /Security phases pending/)
  assert.match(page, /No simulated scan results or vulnerability counts/)
  assert.match(page, /No real code scans yet/)
})

test('fetch is aborted during unmount or refresh', () => {
  assert.match(hook, /new AbortController\(\)/)
  assert.match(hook, /return \(\) => controller\.abort\(\)/)
})
