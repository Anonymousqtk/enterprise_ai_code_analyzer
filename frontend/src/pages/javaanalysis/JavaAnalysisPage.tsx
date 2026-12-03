import { Icon } from '../../shared/components/Icon'
import { isUuid } from '../../features/iam/api/iam'
import { useJavaAnalysisWorkspace } from './useJavaAnalysisWorkspace'
import { useUnifiedJavaIssues } from './useUnifiedJavaIssues'
import { ProjectSetup } from './ProjectSetup'
import { AnalysisSummary } from './AnalysisSummary'
import { HistoryPanel } from './HistoryPanel'
import { CoverageEvidence } from './CoverageEvidence'
import { LanguageScope } from './LanguageScope'
import { JavaEngineReadiness } from './JavaEngineReadiness'
import { PmdEnginePanel } from './PmdEnginePanel'
import { SourceEnginePanel } from './SourceEnginePanel'
import { FindingsReview } from './FindingsReview'
import './java-analysis.css'

export function JavaAnalysisPage(){
  const w=useJavaAnalysisWorkspace()
  const javaCount=(w.index?.snapshotId===w.snapshot?w.index:undefined)?.languages
    .filter(lang=>lang.language==='Java').reduce((sum,lang)=>sum+lang.files,0)??0
  const combined=useUnifiedJavaIssues(w.org,w.project,w.snapshot,
    w.currentRun,w.findings,w.reloadCount)
  const runAvailable=Boolean(w.currentRun||combined.status.some(item=>
    item.status==='SUCCEEDED'))
  return <main className="dashboard p10-page p10-page--remediation" id="main"
    aria-labelledby="p10-title">
    <header className="p10-review-header">
      <div><span className="micro-label">ATLAS / P10 · JAVA CODE REVIEW</span>
        <h1 id="p10-title">Vấn đề mã nguồn và hướng khắc phục</h1>
        <p>Ưu tiên lỗi cần xử lý, không liệt kê file đã quét thành công.</p>
        <div className="p10-review-project">
          <strong>{w.selectedOrg?.name||'Chưa chọn tổ chức'}</strong>
          <span>/</span>
          <strong>{w.selectedProject?.name||'Chưa chọn dự án'}</strong>
        </div>
      </div>
      <button type="button" className="p10-quiet" onClick={w.reload}>
        <Icon name="refresh" size={16}/> Làm mới kết quả
      </button>
    </header>

    <nav className="p10-quicknav" aria-label="Đi đến nội dung Java Code Review">
      <a href="#p10-findings">Vấn đề cần xử lý</a>
      <a href="#p10-evidence">Tổng file đã quét</a>
      <a href="#p10-config">Chạy phân tích</a>
      <a href="#p10-tools">Công cụ</a>
      <a href="#p10-history">Lịch sử</a>
    </nav>

    {w.error&&<div className="p10-alert" role="alert">
      <Icon name="shield" size={18}/><div><strong>Không thể hoàn thành thao tác</strong>
        <p>{w.error}</p></div>
      <button type="button" onClick={()=>{w.setError('');w.reload()}}>Thử tải lại</button>
    </div>}
    {w.notice&&<div className="p10-alert p10-alert--success" role="status">
      <Icon name="check" size={18}/><p>{w.notice}</p></div>}

    <section id="p10-overview">
      <AnalysisSummary hasProject={isUuid(w.project)} hasSnapshot={isUuid(w.snapshot)}
        indexed={!!w.index&&w.index.snapshotId===w.snapshot} javaFilesIndexed={javaCount}
        enabledRulesConfigured={w.selectedProfile?.rules.filter(rule=>rule.enabled).length}
        hasPolicy={!!w.selectedProfile} indexLoading={w.indexLoading}
        evidenceLoading={w.evidenceLoading} run={w.currentRun}
        coverage={w.coverage} findings={w.findings} issues={combined.issues}/>
    </section>

    <FindingsReview org={w.org} project={w.project}
      issues={combined.issues} engineStatuses={combined.status}
      warning={combined.warning} loading={combined.loading||w.evidenceLoading}
      hasRun={runAvailable}/>
    <CoverageEvidence run={w.currentRun} coverage={w.coverage}
      loading={w.evidenceLoading}/>

    <details id="p10-config" className="p10-section-fold" open={!w.currentRun}>
      <summary><span><Icon name="settings" size={17}/>
        Chọn dự án và chạy lượt phân tích mới</span>
        <small>{w.currentRun?'Đang xem kết quả đã lưu · Bấm để thay đổi':'Cần chọn nguồn Java và Policy'}</small>
      </summary>
      <ProjectSetup orgs={w.orgs} projects={w.projectList} sources={w.sources}
        policies={w.profileList} org={w.org} project={w.project} snapshot={w.snapshot}
        profile={w.profile} index={w.index} indexLoading={w.indexLoading}
        loading={w.loading} running={w.running} onOrg={w.setOrg}
        onProject={w.setProject} onSnapshot={w.setSnapshot}
        onProfile={w.setProfile} onRun={()=>void w.execute()}
        onReload={w.reload} onRetryOrgs={w.reloadOrganizations}/>
    </details>

    <details id="p10-tools" className="p10-section-fold">
      <summary><span><Icon name="layers" size={17}/>
        Công cụ và cấu hình phân tích Java</span>
        <small>AST · PMD · Checkstyle · Semgrep · Engine chưa tích hợp</small>
      </summary>
      <JavaEngineReadiness org={w.org} project={w.project}/>
      <PmdEnginePanel org={w.org} project={w.project} snapshot={w.snapshot}
        javaCount={javaCount} onRunComplete={w.reload}/>
      <div className="p10-source-grid">
        <SourceEnginePanel engine="checkstyle" org={w.org} project={w.project}
          snapshot={w.snapshot} javaCount={javaCount} onRunComplete={w.reload}/>
        <SourceEnginePanel engine="semgrep" org={w.org} project={w.project}
          snapshot={w.snapshot} javaCount={javaCount} onRunComplete={w.reload}/>
      </div>
    </details>

    <details id="p10-history" className="p10-section-fold">
      <summary><span><Icon name="clock" size={17}/>
        Lịch sử, ngôn ngữ và kiểm toán</span>
        <small>{w.history.length} lượt AST · Nhật ký kỹ thuật</small>
      </summary>
      <HistoryPanel runs={w.history} sources={w.sources} selected={w.selectedRun}
        onSelect={w.chooseRun}/>
      <LanguageScope index={w.index?.snapshotId===w.snapshot?w.index:null}
        loading={w.indexLoading}/>
    </details>

    <footer className="p10-footer">
      <p>Kết quả là tín hiệu từ các engine đã chạy trên snapshot được chọn.
        Mã sửa minh họa chưa phải bản vá được xác minh; hãy kiểm thử trước khi áp dụng.
        P10 chưa nghiệm thu, không thay thế kiểm tra bảo mật và luồng dữ liệu chuyên sâu.</p>
    </footer>
  </main>
}
