import { readFileSync } from 'node:fs'
import test from 'node:test'
import assert from 'node:assert/strict'

const api = readFileSync(new URL('../src/features/identity/api/identity.ts', import.meta.url), 'utf8')
const page = readFileSync(new URL('../src/pages/identity/IdentityPage.tsx', import.meta.url), 'utf8')
const config = readFileSync(new URL('../vite.config.ts', import.meta.url), 'utf8')

test('identity client does not store tokens, accepts only validated profile', () => {
  assert.match(api, /response\.status === 401/)
  assert.match(api, /isIdentity\(value\)/)
  assert.doesNotMatch(api, /localStorage|sessionStorage|document\.cookie/)
})

test('session logout obtains CSRF token before POST', () => {
  assert.match(api, /fetch\('\/api\/v1\/identity\/csrf'/)
  assert.match(api, /method: 'POST'/)
  assert.match(api, /\[token\.headerName\]: token\.token/)
})

test('UI links to real OIDC authorization endpoint, no fake password login', () => {
  assert.match(page, /href="\/oauth2\/authorization\/enterprise"/)
  assert.match(page, /oidc-session/)
  assert.doesNotMatch(page, /type="password"/)
})

test('dev proxy includes OAuth2 authorization and callback paths', () => {
  assert.match(config, /'\/oauth2'/)
  assert.match(config, /'\/login\/oauth2'/)
})
