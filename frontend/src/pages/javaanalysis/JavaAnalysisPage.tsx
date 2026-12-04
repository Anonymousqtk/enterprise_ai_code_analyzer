import { useEffect,useState,type KeyboardEvent } from 'react'
import { Icon } from '../../shared/components/Icon'
import { isUuid } from '../../features/iam/api/iam'
import type { EngineCapability } from '../../features/javaanalysis/api/javaAnalysis'
import { useJavaAnalysisWorkspace } from './useJavaAnalysisWorkspace'
import { useUnifiedJavaIssues } from './useUnifiedJavaIssues'
import { ProjectSetup } from './ProjectSetup'
import { AnalysisSummary } from './AnalysisSummary'
import { HistoryPanel } from './HistoryPanel'
import { CoverageEvidence } from './CoverageEvidence'
import { LanguageScope } from './LanguageScope'
import { JavaEngineReadiness } from './JavaEngineReadiness'
import { EngineActivationGuide } from './EngineActivationGuide'
import { PmdEnginePanel } from './PmdEnginePanel'
import { SourceEnginePanel } from './SourceEnginePanel'
import { ExternalEnginePanel } from './ExternalEnginePanel'
import { FindingsReview } from './FindingsReview'
import { ScanProgress,useScanRunProgress,type RunEngine } from './ScanRunProgress'
import './java-analysis.css'
import './java-analysis-workspace.css'
import './java-analysis-progress.css'

type WorkspaceTab='issues'|'tools'|'coverage'|'history'
const tabs:{id:WorkspaceTab;label:string;note:string}[]=[
  {id:'issues',label:'Vấn đề cần xử lý',note:'Ưu tiên'},
  {id:'tools',label:'Công cụ phân tích',note:'Chọn một'},
  {id:'coverage',label:'Độ bao phủ',note:'Số liệu'},
  {id:'history',label:'Lịch sử',note:'Kiểm toán'}
]

export function JavaAnalysisPage(){
  const w=useJavaAnalysisWorkspace()
  const [activeTab,setActiveTab]=useState<WorkspaceTab>('issues')
  const [selectedTool,setSelectedTool]=useState('java-ast')
  const [selectedEngine,setSelectedEngine]=useState<EngineCapability|null>(null)
  const scanProgress=useScanRunProgress()
  const scanScope=[w.org,w.project,w.snapshot].join('|')
  const javaCount=(w.index?.snapshotId===w.snapshot?w.index:undefined)?.languages
    .filter(lang=>lang.language==='Java').reduce((sum,lang)=>sum+lang.files,0)??0
  const combined=useUnifiedJavaIssues(w.org,w.project,w.snapshot,
    w.currentRun,w.findings,w.reloadCount)
  const runAvailable=Boolean(w.currentRun||combined.status.some(item=>
    item.status==='SUCCEEDED'))

  useEffect(()=>{
    setSelectedTool('java-ast')
    setSelectedEngine(null)
  },[w.org,w.project])

  function openTool(engine:EngineCapability){
    setSelectedTool(engine.id)
    setSelectedEngine(engine)
  }
  function navigateAction(target:string){
    if(target==='#p10-evidence')setActiveTab('coverage')
    else if(target==='#p10-findings')setActiveTab('issues')
    else if(target==='#p10-setup'||target==='#p10-config'||target==='#p10-tools'){
      setActiveTab('tools')
      setSelectedTool('java-ast')
    }
  }
  function handleTabKeys(event:KeyboardEvent<HTMLElement>){
    const current=tabs.findIndex(tab=>tab.id===activeTab)
    let next=current
    if(event.key==='ArrowRight')next=(current+1)%tabs.length
    else if(event.key==='ArrowLeft')next=(current+tabs.length-1)%tabs.length
    else if(event.key==='Home')next=0
    else if(event.key==='End')next=tabs.length-1
    else return
    event.preventDefault()
    setActiveTab(tabs[next].id)
    document.getElementById('p10-tab-'+tabs[next].id)?.focus()
  }
  async function runAst(){
    const scope=scanScope
    if(scanProgress.running('java-ast',scope)||w.running)return
    scanProgress.start('java-ast',scope)
    try{
      const result=await w.execute()
      scanProgress.finish('java-ast',scope,!result?'error':
        result.status==='COMPLETE'?'success':'partial',
        !result?'Không thể hoàn tất lượt phân tích. Kiểm tra thông báo lỗi ở trên.':
        result.status==='COMPLETE'?'Đã kiểm tra '+result.scannedFiles+' file Java trong phạm vi AST.':
          'Đã quét '+result.scannedFiles+'/'+result.javaFiles+
            ' file Java. Có giới hạn hoặc quy tắc chưa thực thi; xem Độ bao phủ.')
    }catch(error){
      scanProgress.finish('java-ast',scope,'error',
        error instanceof Error?error.message:'Không thể hoàn tất lượt phân tích AST.')
    }
  }
  const scanKeys:RunEngine[]=['java-ast','pmd-java','checkstyle','semgrep']
  const runningScans=scanProgress.inScope(scanScope).filter(item=>item.status==='running')
  const selectedProgress=scanKeys.includes(selectedTool as RunEngine)
    ?scanProgress.get(selectedTool as RunEngine,scanScope):undefined
  const tabId='p10-tab-'+activeTab

  return <main className="dashboard p10-page p10-page--remediation p10-page--focused" id="main"
    aria-labelledby="p10-title">
    <header className="p10-review-header">
      <div className="p10-review-heading">
        <span className="micro-label">ATLAS / P10 · JAVA CODE REVIEW</span>
        <h1 id="p10-title">Java Analysis</h1>
        <p>Chỉ tập trung vấn đề cần sửa và công cụ đang sử dụng.</p>
        <div className="p10-review-project">
          <strong>{w.selectedOrg?.name||'Chưa chọn tổ chức'}</strong>
          <span>/</span>
          <strong>{w.selectedProject?.name||'Chưa chọn dự án'}</strong>
          {w.selectedSource&&<span className="p10-current-snapshot">
            {w.selectedSource.displayName}</span>}
        </div>
      </div>
      <div className="p10-review-actions">
        <button type="button" className="p10-quiet" onClick={w.reload}>
          <Icon name="refresh" size={15}/> Làm mới
        </button>
        <button type="button" className="p10-primary p10-start-action"
          onClick={()=>{setSelectedTool('java-ast');setActiveTab('tools')}}>
          <Icon name="scan" size={16}/> Chạy phân tích
        </button>
      </div>
    </header>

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
        coverage={w.coverage} findings={w.findings} issues={combined.issues}
        onNavigate={navigateAction}/>
    </section>

    {runningScans.filter(item=>activeTab!=='tools'||item.engine!==selectedTool)
      .map(item=><div className="p10-scan-floating" key={item.engine}>
        <ScanProgress state={item} compact/>
        <button type="button" className="p10-scan-open-tool" onClick={()=>{
          setSelectedTool(item.engine);setActiveTab('tools')
        }}>Mở công cụ</button>
      </div>)}

    <nav className="p10-workspace-tabs" role="tablist" onKeyDown={handleTabKeys}
      aria-label="Không gian làm việc Java Analysis">
      {tabs.map(tab=><button key={tab.id} type="button" role="tab"
        id={'p10-tab-'+tab.id} aria-controls="p10-workspace-panel"
        aria-selected={activeTab===tab.id} tabIndex={activeTab===tab.id?0:-1}
        className={'p10-workspace-tab'+(activeTab===tab.id?' is-active':'')}
        onClick={()=>setActiveTab(tab.id)}>
        <span>{tab.label}</span><small>{tab.id==='issues'
          ?combined.issues.length+' cảnh báo':tab.note}</small>
      </button>)}
    </nav>

    <div key={activeTab} id="p10-workspace-panel" role="tabpanel"
      aria-labelledby={tabId} tabIndex={0} className="p10-workspace-panel">
      {activeTab==='issues'&&<>
        {!runAvailable&&<div className="p10-start-hint">
          <span>Chưa có kết quả cho snapshot này.</span>
          <button type="button" onClick={()=>setActiveTab('tools')}>Chọn công cụ để quét</button>
        </div>}
        <FindingsReview org={w.org} project={w.project}
          issues={combined.issues} engineStatuses={combined.status}
          warning={combined.warning} loading={combined.loading||w.evidenceLoading}
          hasRun={runAvailable}/>
      </>}

      {activeTab==='tools'&&<div id="p10-tools" className="p10-tool-workbench">
        <JavaEngineReadiness org={w.org} project={w.project}
          refreshToken={w.reloadCount} selectedId={selectedTool} onSelect={openTool}/>
        <section key={selectedTool} id="p10-tool-detail" className="p10-tool-detail"
          aria-label="Khu vực sử dụng công cụ được chọn">
          <div className="p10-tool-workbench-toolbar">
            <span role="status">Đang sử dụng: <strong>{selectedEngine?.id===selectedTool?
              selectedEngine.name:selectedTool==='java-ast'?'JavaParser AST':selectedTool}</strong></span>
            {runAvailable&&<button type="button" onClick={()=>setActiveTab('issues')}>
              Xem các vấn đề đã phát hiện
            </button>}
          </div>
          <ScanProgress state={selectedProgress}/>
          {selectedTool==='java-ast'&&<div id="p10-config" className="p10-tool-ast">
            <div className="p10-tool-detail-head">
              <div><span className="micro-label">JAVA PARSER · AST</span>
                <h2>Phân tích cấu trúc Java</h2>
                <p>Chọn snapshot và policy, sau đó chạy bộ kiểm tra AST hiện có.</p>
              </div>
              <span className="p10-tag p10-tag--warn">Phạm vi giới hạn</span>
            </div>
            <ProjectSetup orgs={w.orgs} projects={w.projectList} sources={w.sources}
              policies={w.profileList} org={w.org} project={w.project} snapshot={w.snapshot}
              profile={w.profile} index={w.index} indexLoading={w.indexLoading}
              loading={w.loading} running={w.running||scanProgress.running('java-ast',scanScope)} onOrg={w.setOrg}
              onProject={w.setProject} onSnapshot={w.setSnapshot}
              onProfile={w.setProfile} onRun={()=>void runAst()}
              onReload={w.reload} onRetryOrgs={w.reloadOrganizations}/>
          </div>}
          {selectedTool==='pmd-java'&&
            <PmdEnginePanel org={w.org} project={w.project} snapshot={w.snapshot}
              javaCount={javaCount} onRunComplete={w.reload}
              scanRunning={scanProgress.running('pmd-java',scanScope)}
              onScanStart={()=>scanProgress.start('pmd-java',scanScope)}
              onScanFinish={(outcome,detail)=>scanProgress.finish('pmd-java',scanScope,outcome,detail)}/>}
          {(selectedTool==='checkstyle'||selectedTool==='semgrep')&&
            <SourceEnginePanel engine={selectedTool} org={w.org} project={w.project}
              snapshot={w.snapshot} javaCount={javaCount} onRunComplete={w.reload}
              scanRunning={scanProgress.running(selectedTool,scanScope)}
              onScanStart={()=>scanProgress.start(selectedTool,scanScope)}
              onScanFinish={(outcome,detail)=>scanProgress.finish(selectedTool,scanScope,outcome,detail)}/>}
          {(selectedTool==='sonarqube'||selectedTool==='dependency-check')&&
            <ExternalEnginePanel engine={selectedTool} org={w.org}
              project={w.project} snapshot={w.snapshot}/>}
          {selectedTool!=='java-ast'&&selectedTool!=='pmd-java'&&
            selectedTool!=='checkstyle'&&selectedTool!=='semgrep'&&
            selectedTool!=='sonarqube'&&selectedTool!=='dependency-check'&&
            <div className="p10-tool-coming-soon">
              <span className="micro-label">CHƯA THỂ CHẠY TẠI P10</span>
              <h2>{selectedEngine?.name||'Engine chưa tích hợp'}</h2>
              <p>{selectedEngine?.limitation||'Công cụ chưa có worker được nghiệm thu.'}</p>
              {selectedEngine&&<EngineActivationGuide engine={selectedEngine}/>}
              <p className="p10-tool-notice">Chưa có nút quét cho công cụ này.
                P10 không tính kết quả của engine chưa tích hợp vào độ bao phủ.</p>
            </div>}
        </section>
      </div>}

      {activeTab==='coverage'&&<CoverageEvidence run={w.currentRun}
        coverage={w.coverage} loading={w.evidenceLoading}/>}

      {activeTab==='history'&&<div id="p10-history" className="p10-history-focus">
        <HistoryPanel runs={w.history} sources={w.sources} selected={w.selectedRun}
          onSelect={id=>{w.chooseRun(id);setActiveTab('issues')}}/>
        <details className="p10-history-secondary">
          <summary>Thành phần ngôn ngữ và chỉ mục mã nguồn</summary>
          <LanguageScope index={w.index?.snapshotId===w.snapshot?w.index:null}
            loading={w.indexLoading}/>
        </details>
      </div>}
    </div>
    <footer className="p10-footer">
      <p>Kết quả là tín hiệu từ các engine đã chạy trên snapshot được chọn.
        Mã sửa minh họa chưa phải bản vá được xác minh; hãy kiểm thử trước khi áp dụng.
        P10 chưa nghiệm thu, không thay thế kiểm tra bảo mật và luồng dữ liệu chuyên sâu.</p>
    </footer>
  </main>
}
