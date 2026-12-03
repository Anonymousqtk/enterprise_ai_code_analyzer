import test from 'node:test'
import assert from 'node:assert/strict'
import {readFileSync} from 'node:fs'
const app=readFileSync(new URL('../src/app/App.tsx',import.meta.url),'utf8')
const api=readFileSync(new URL('../src/features/javaanalysis/api/javaAnalysis.ts',import.meta.url),'utf8')
const page=readFileSync(new URL('../src/pages/javaanalysis/JavaAnalysisPage.tsx',import.meta.url),'utf8')
test('P10 has a separately navigable Java Analysis screen',()=>{
  assert.match(app,/if \(hash === '#java-analysis'\) return 'javaanalysis'/)
  assert.match(app,/href: '#java-analysis', available: true/)
  assert.match(app,/currentPage === 'javaanalysis' \? <JavaAnalysisPage \/>/)
})
test('P10 only accepts scoped authenticated requests with CSRF on execution',()=>{
  assert.match(api,/\/projects\//)
  assert.match(api,/credentials:'same-origin'/)
  assert.match(api,/csrfHeader\(\)/)
  assert.match(api,/policyVersion/)
})
test('P10 UI does not claim AST, code execution or proven vulnerabilities',()=>{
  assert.match(page,/Chưa hỗ trợ AST/)
  assert.match(page,/không chứng minh lỗ hổng/)
  assert.match(page,/sourceSha256/)
  assert.match(page,/skippedFiles/)
})
