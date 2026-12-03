import test from 'node:test'
import assert from 'node:assert/strict'
import {readFileSync} from 'node:fs'
const route=readFileSync(new URL('../src/app/App.tsx',import.meta.url),'utf8')
const api=readFileSync(new URL('../src/features/explorer/api/explorer.ts',import.meta.url),'utf8')
const page=readFileSync(new URL('../src/pages/explorer/SourceExplorerPage.tsx',import.meta.url),'utf8')
const tree=readFileSync(new URL('../src/pages/explorer/SourceTree.tsx',import.meta.url),'utf8')

test('P07 routes independently from P06 code upload screen',()=>{
  assert.match(route,/if \(hash === '#explorer'\) return 'explorer'/)
  assert.match(route,/href: '#explorer', available: true/)
  assert.match(route,/currentPage === 'explorer' \? <SourceExplorerPage \/>/)
  assert.match(route,/href: '#analysis', available: true/)
})
test('P07 API enforces server endpoints, CSRF on build and no client role grants',()=>{
  assert.match(api,/\/explorer/)
  assert.match(api,/csrfHeader\(\)/)
  assert.match(api,/method:'POST'/)
  assert.doesNotMatch(api,/localStorage|sessionStorage|mock/)
})
test('P07 uses real snapshot list and has explicit empty, running and scope states',()=>{
  assert.match(page,/snapshots\(org,project,controller\.signal\)/)
  assert.match(page,/explorer\.readIndex/)
  assert.match(page,/explorer\.buildIndex/)
  assert.match(page,/Chưa có snapshot trong Project/)
  assert.match(page,/Chưa chạy analyzer hoặc AI/)
})
test('P07 file tree is constructed from snapshot indexed paths',()=>{
  assert.match(tree,/file\.path\.split\('\/'\)/)
  assert.match(tree,/aria-expanded/)
  assert.match(tree,/onSelect\(file\.path\)/)
})
