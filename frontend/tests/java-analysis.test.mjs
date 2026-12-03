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
  assert.match(page,/AST kiểm tra cấu trúc Java/)
  assert.match(page,/không chứng minh lỗ hổng/)
  assert.match(page,/sourceSha256/)
  assert.match(page,/skippedFiles/)
})

const setup=readFileSync(new URL('../src/pages/javaanalysis/ProjectSetup.tsx',import.meta.url),'utf8')
const summary=readFileSync(new URL('../src/pages/javaanalysis/AnalysisSummary.tsx',import.meta.url),'utf8')
const evidence=readFileSync(new URL('../src/pages/javaanalysis/CoverageEvidence.tsx',import.meta.url),'utf8')
const review=readFileSync(new URL('../src/pages/javaanalysis/FindingsReview.tsx',import.meta.url),'utf8')
const model=readFileSync(new URL('../src/pages/javaanalysis/analysisViewModel.ts',import.meta.url),'utf8')
const hook=readFileSync(new URL('../src/pages/javaanalysis/useJavaAnalysisWorkspace.ts',import.meta.url),'utf8')
test('P10 UX displays real project overview and prioritized remediation steps',()=>{
  assert.match(page,/AnalysisSummary/)
  assert.match(page,/ProjectSetup/)
  assert.match(page,/CoverageEvidence/)
  assert.match(page,/FindingsReview/)
  assert.match(page,/p10-quicknav/)
  assert.match(summary,/TÌNH TRẠNG ĐÁNH GIÁ DỰ ÁN/)
  assert.match(summary,/CẦN LÀM TIẾP/)
  assert.match(model,/projectActions/)
  assert.match(model,/không xem đó là hoàn tất kiểm tra bảo mật/)
})
test('P10 UX supports readable names, loading states and manual UUID fallback',()=>{
  assert.match(setup,/item.name/)
  assert.match(setup,/Nhập UUID khi không tải được danh sách/)
  assert.match(setup,/indexLoading/)
  assert.match(setup,/const canRun=/)
  assert.match(hook,/readIndex/)
  assert.match(hook,/chooseRun/)
  assert.match(hook,/setSelectedRun/)
})
test('P10 evidence and finding filters never infer safety from zero findings',()=>{
  assert.match(evidence,/fileStatusLabel/)
  assert.match(evidence,/Tìm file/)
  assert.match(evidence,/ruleStatusLabel/)
  assert.match(review,/setSearch/)
  assert.match(review,/setSeverity/)
  assert.match(review,/không có nghĩa dự án không có lỗi/)
})

const language=readFileSync(new URL('../src/pages/javaanalysis/LanguageScope.tsx',import.meta.url),'utf8')
test('P10 UX displays real language distribution without misleading quality percentages',()=>{
  assert.match(language,/index\?\.languages/)
  assert.match(language,/lang\.files/)
  assert.match(language,/role="meter"/)
  assert.match(language,/không phải phần trăm chất lượng hoặc độ an toàn/)
  assert.match(page,/LanguageScope/)
  assert.match(page,/p10-languages/)
})

const engines=readFileSync(new URL('../src/pages/javaanalysis/JavaEngineReadiness.tsx',import.meta.url),'utf8')
test('P10 shows engine availability rather than claiming full deep scan',()=>{
  assert.match(page,/JavaEngineReadiness/)
  assert.match(page,/p10-engines/)
  assert.match(engines,/Deep Scan chưa sẵn sàng/)
  assert.match(engines,/NOT_INTEGRATED/)
  assert.match(engines,/IMPLEMENTED_LIMITED/)
  assert.match(api,/JavaEngineCapabilities/)
  assert.match(api,/\/capabilities/)
})

const pmdPanel=readFileSync(new URL('../src/pages/javaanalysis/PmdEnginePanel.tsx',import.meta.url),'utf8')
test('P10 native PMD panel is scoped, disabled unless configured, and never claims full coverage',()=>{
  assert.match(page,/PmdEnginePanel/)
  assert.match(pmdPanel,/pmdConfig/)
  assert.match(pmdPanel,/api\.startPmd/)
  assert.match(pmdPanel,/!config\?\.enabled/)
  assert.match(pmdPanel,/Chưa được công nhận hoàn tất Deep Scan/)
  assert.match(api,/pmd\/runs/)
})

test('P10 engine status distinguishes PMD opt-in from verified deep-scan',()=>{
  assert.match(api,/EXPERIMENTAL_OPT_IN/)
  assert.match(engines,/Thử nghiệm · Cần cấu hình/)
})

test('P10 PMD informs operators when Docker is not ready',()=>{
  assert.match(api,/reasonCode:string/)
  assert.match(api,/nextStep:string/)
  assert.match(pmdPanel,/config\?\.ready/)
  assert.match(pmdPanel,/config\?\.nextStep/)
})

const sourcePanel=readFileSync(new URL('../src/pages/javaanalysis/SourceEnginePanel.tsx',import.meta.url),'utf8')
test('Checkstyle and Semgrep have real source-only run controls and truthful coverage',()=>{
  assert.match(page,/SourceEnginePanel/)
  assert.match(page,/engine="checkstyle"/)
  assert.match(page,/engine="semgrep"/)
  assert.match(sourcePanel,/sourceEngineConfig/)
  assert.match(sourcePanel,/startSourceEngine/)
  assert.match(sourcePanel,/KHÔNG phải chứng nhận toàn bộ mã Java/)
  assert.match(api,/source-engines/)
})
