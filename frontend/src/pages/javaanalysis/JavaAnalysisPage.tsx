import { Icon } from '../../shared/components/Icon'
import { isUuid } from '../../features/iam/api/iam'
import { useJavaAnalysisWorkspace } from './useJavaAnalysisWorkspace'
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
  return <main className="dashboard p10-page" id="main" aria-labelledby="p10-title">
    <section className="p10-page-header">
      <div><div className="eyebrow"><span className="eyebrow-line"/> ATLAS / P10 · PROJECT QUALITY</div>
        <h1 id="p10-title">Java Analysis <span>Dashboard</span></h1>
        <p>Hiểu tình trạng mã nguồn, độ bao phủ và các việc cần xử lý tiếp theo — dựa trên dữ liệu phân tích thật.</p>
        <div className="p10-breadcrumb">
          <Icon name="layers" size={15}/>
          <strong>{w.selectedOrg?.name||'Chưa chọn tổ chức'}</strong>
          <Icon name="chevron" size={13}/>
          <strong>{w.selectedProject?.name||'Chưa chọn dự án'}</strong>
          <span className="p10-header-scope">P10 · Java lexical MVP</span>
        </div>
      </div>
      <button type="button" className="p10-quiet p10-header-refresh" onClick={w.reload}>
        <Icon name="refresh" size={16}/> Cập nhật dữ liệu</button>
    </section>

    <nav className="p10-quicknav" aria-label="Đi đến nội dung phân tích">
      <a href="#p10-overview">Tổng quan</a>
      <a href="#p10-actions">Việc cần làm</a>
      <a href="#p10-setup">Thiết lập & chạy</a>
      <a href="#p10-history">Lịch sử</a>
      <a href="#p10-languages">Ngôn ngữ</a>
      <a href="#p10-engines">Engine</a>
      <a href="#p10-pmd">PMD</a>
      <a href="#p10-checkstyle">Checkstyle</a>
      <a href="#p10-semgrep">Semgrep</a>
      <a href="#p10-evidence">Độ bao phủ</a>
      <a href="#p10-findings">Tín hiệu phát hiện</a>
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
        indexed={!!w.index&&w.index.snapshotId===w.snapshot}
        javaFilesIndexed={(w.index?.snapshotId===w.snapshot?w.index:undefined)?.languages.filter(lang=>lang.language==='Java')
          .reduce((sum,lang)=>sum+lang.files,0)}
        enabledRulesConfigured={w.selectedProfile?.rules.filter(rule=>rule.enabled).length}
        hasPolicy={!!w.selectedProfile}
        indexLoading={w.indexLoading} evidenceLoading={w.evidenceLoading}
        run={w.currentRun} coverage={w.coverage} findings={w.findings}/>
    </section>

    <ProjectSetup orgs={w.orgs} projects={w.projectList} sources={w.sources}
      policies={w.profileList} org={w.org} project={w.project} snapshot={w.snapshot}
      profile={w.profile} index={w.index} indexLoading={w.indexLoading}
      loading={w.loading} running={w.running}
      onOrg={w.setOrg} onProject={w.setProject} onSnapshot={w.setSnapshot}
      onProfile={w.setProfile} onRun={()=>void w.execute()}
      onReload={w.reload} onRetryOrgs={w.reloadOrganizations}/>

    <div id="p10-history">
      <HistoryPanel runs={w.history} sources={w.sources} selected={w.selectedRun}
        onSelect={w.chooseRun}/>
    </div>
    <LanguageScope index={w.index?.snapshotId===w.snapshot?w.index:null}
      loading={w.indexLoading}/>
    <JavaEngineReadiness org={w.org} project={w.project}/>
    <PmdEnginePanel org={w.org} project={w.project} snapshot={w.snapshot}
      javaCount={(w.index?.snapshotId===w.snapshot?w.index:undefined)?.languages
        .filter(lang=>lang.language==='Java')
        .reduce((sum,lang)=>sum+lang.files,0)??0}/>
    <div className="p10-source-section">
      <div className="p10-source-section-head">
        <div>
          <span className="micro-label">P10.2 / SOURCE ENGINES</span>
          <h2>Kiểm tra mã nguồn bổ sung</h2>
        </div>
        <small>Chọn công cụ · Xem trạng thái · Chạy khi sẵn sàng</small>
      </div>
      <div className="p10-source-grid">
        <SourceEnginePanel engine="checkstyle" org={w.org} project={w.project}
          snapshot={w.snapshot} javaCount={(w.index?.snapshotId===w.snapshot?w.index:undefined)?.languages
            .filter(lang=>lang.language==='Java')
            .reduce((sum,lang)=>sum+lang.files,0)??0}/>
        <SourceEnginePanel engine="semgrep" org={w.org} project={w.project}
          snapshot={w.snapshot} javaCount={(w.index?.snapshotId===w.snapshot?w.index:undefined)?.languages
            .filter(lang=>lang.language==='Java')
            .reduce((sum,lang)=>sum+lang.files,0)??0}/>
      </div>
    </div>
    <CoverageEvidence run={w.currentRun} coverage={w.coverage} loading={w.evidenceLoading}/>
    <FindingsReview run={w.currentRun} findings={w.findings} loading={w.evidenceLoading}/>

    <footer className="p10-footer">
      <div><strong>Phạm vi kỹ thuật</strong>
        <p>AST kiểm tra cấu trúc Java; chưa phân giải đầy đủ symbol hoặc data flow. Tín hiệu phân tích không chứng minh lỗ hổng
          và 0 findings không đồng nghĩa mã nguồn an toàn. Cần xem bằng chứng từng file/rule.</p></div>
      {w.currentRun&&<small>Lượt phân tích: {w.currentRun.id.slice(0,8)} ·
        SHA-256: {w.currentRun.sourceSha256.slice(0,12)}… ·
        {w.currentRun.skippedFiles} file chưa quét</small>}
    </footer>
  </main>
}
