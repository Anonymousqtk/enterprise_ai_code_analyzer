import { useEffect,useState } from 'react'
import { organizations,projects,type Organization,type Project } from '../../features/workspace/api/workspace'
import { snapshots,type SourceSnapshot } from '../../features/ingestion/api/sources'
import { profiles,type Profile } from '../../features/policy/api/policies'
import { isUuid } from '../../features/iam/api/iam'
import * as api from '../../features/javaanalysis/api/javaAnalysis'
import type { JavaRun,JavaFinding,JavaCoverage } from '../../features/javaanalysis/api/javaAnalysis'
import './java-analysis.css'

export function JavaAnalysisPage(){
  const [orgs,setOrgs]=useState<Organization[]>([])
  const [projectsList,setProjects]=useState<Project[]>([])
  const [org,setOrg]=useState('')
  const [project,setProject]=useState('')
  const [sources,setSources]=useState<SourceSnapshot[]>([])
  const [profileList,setProfiles]=useState<Profile[]>([])
  const [snapshot,setSnapshot]=useState('')
  const [profile,setProfile]=useState('')
  const [history,setHistory]=useState<JavaRun[]>([])
  const [selectedRun,setSelectedRun]=useState('')
  const [findings,setFindings]=useState<JavaFinding[]>([])
  const [coverage,setCoverage]=useState<JavaCoverage|null>(null)
  const [busy,setBusy]=useState(false)
  const [message,setMessage]=useState('')
  const [refresh,setRefresh]=useState(0)
  useEffect(()=>{
    const controller=new AbortController()
    organizations(controller.signal).then(items=>{
      if(!controller.signal.aborted){setOrgs(items);setOrg(value=>value||items[0]?.id||'')}
    }).catch(()=>{if(!controller.signal.aborted)setMessage('Không tải được tổ chức; có thể nhập UUID thủ công.')})
    return ()=>controller.abort()
  },[])
  useEffect(()=>{
    const controller=new AbortController()
    setProjects([]);setProject('')
    if(isUuid(org))projects(org,controller.signal).then(items=>{
      if(!controller.signal.aborted)setProjects(items)
    }).catch(error=>{if(!controller.signal.aborted)setMessage(String(error))})
    return ()=>controller.abort()
  },[org])
  useEffect(()=>{
    const controller=new AbortController()
    setSources([]);setProfiles([]);setHistory([]);setFindings([]);setCoverage(null)
    setSnapshot('');setProfile('')
    if(!isUuid(org)||!isUuid(project))return
    Promise.all([snapshots(org,project,controller.signal),
      profiles(org,project,controller.signal),api.runs(org,project,controller.signal)])
      .then(([files,policies,runs])=>{
        if(controller.signal.aborted)return
        setSources(files);setProfiles(policies);setHistory(runs)
        setSnapshot(files[0]?.id||'');setProfile(policies[0]?.id||'')
        setSelectedRun(current=>runs.some(item=>item.id===current)?current:'')
      }).catch(error=>{if(!controller.signal.aborted)setMessage(String(error))})
    return ()=>controller.abort()
  },[org,project,refresh])
  useEffect(()=>{
    if(!selectedRun){setFindings([]);setCoverage(null);return}
    const controller=new AbortController()
    setCoverage(null)
    Promise.all([api.findings(org,project,selectedRun,controller.signal),
      api.coverage(org,project,selectedRun,controller.signal)])
      .then(([items,evidence])=>{
        if(!controller.signal.aborted){setFindings(items);setCoverage(evidence)}
      }).catch(error=>{if(!controller.signal.aborted)setMessage(String(error))})
    return ()=>controller.abort()
  },[selectedRun,org,project])
  async function execute(){
    const policy=profileList.find(item=>item.id===profile)
    if(!isUuid(snapshot)||!policy){setMessage('Chọn snapshot P07 và policy hợp lệ.');return}
    setBusy(true);setMessage('')
    try{
      const run=await api.start(org,project,snapshot,profile,policy.currentVersion)
      setMessage('Đã phân tích: '+run.status+' · '+run.findingCount+' tín hiệu. Kết quả heuristic không chứng minh lỗ hổng.')
      setRefresh(value=>value+1)
      setSelectedRun(run.id)
    }catch(error){setMessage(error instanceof Error?error.message:String(error))}
    finally{setBusy(false)}
  }
  const policy=profileList.find(item=>item.id===profile)
  const current=history.find(item=>item.id===selectedRun)
  return <main className="dashboard" id="main" aria-labelledby="p10-title">
    <section className="page-heading"><div>
      <div className="eyebrow"><span className="eyebrow-line"/> P10 · JAVA ANALYSIS</div>
      <h1 id="p10-title">Java <span>Analysis</span></h1>
      <p>Kiểm tra lexical có giới hạn trên snapshot P07; không build/chạy source. Chưa hỗ trợ AST và data flow.</p>
    </div></section>
    <section className="panel p10-panel">
      <div className="micro-label">01 / AUTHORIZED SOURCE & POLICY</div>
      <h2>Cấu hình phân tích</h2>
      <div className="p10-grid">
        <label>Organization UUID<input list="p10-orgs" value={org}
          onChange={e=>setOrg(e.target.value)}/><datalist id="p10-orgs">
          {orgs.map(item=><option key={item.id} value={item.id}>{item.name}</option>)}
        </datalist></label>
        <label>Project UUID<input list="p10-projects" value={project}
          onChange={e=>setProject(e.target.value)}/><datalist id="p10-projects">
          {projectsList.map(item=><option key={item.id} value={item.id}>{item.name}</option>)}
        </datalist></label>
        <label>Snapshot<select value={snapshot} onChange={e=>setSnapshot(e.target.value)}>
          <option value="">Chọn indexed snapshot</option>
          {sources.map(item=><option value={item.id} key={item.id}>{item.displayName} · {item.id.slice(0,8)}</option>)}
        </select></label>
        <label>Policy revision<select value={profile} onChange={e=>setProfile(e.target.value)}>
          <option value="">Chọn policy</option>
          {profileList.map(item=><option value={item.id} key={item.id}>{item.name} · v{item.currentVersion}</option>)}
        </select></label>
      </div>
      <p className="p10-muted">Revision đã chọn: {policy?'v'+policy.currentVersion:'—'} · chỉ 3/5 rule có heuristic; rule chưa hỗ trợ không được coi là đã chạy.</p>
      <button disabled={busy||!isUuid(project)||!isUuid(snapshot)||!policy}
        onClick={()=>void execute()}>{busy?'Đang phân tích…':'Chạy Java analysis'}</button>
      {message&&<p className="p10-notice" role="status">{message}</p>}
    </section>
    <section className="panel p10-panel">
      <div className="micro-label">02 / ANALYSIS HISTORY</div>
      <h2>Lịch sử phân tích</h2>
      <div className="p10-scroll"><table className="p10-table"><thead>
        <tr><th>Thời điểm</th><th>Snapshot</th><th>Policy</th><th>Trạng thái</th><th>Coverage</th><th>Findings</th></tr>
      </thead><tbody>{history.map(run=><tr key={run.id}>
        <td><button className="p10-link" onClick={()=>setSelectedRun(run.id)}>
          {new Date(run.createdAt).toLocaleString('vi-VN')}</button></td>
        <td>{run.snapshotId.slice(0,8)}</td><td>v{run.policyVersion}</td>
        <td>{run.status}</td><td>{run.scannedFiles}/{run.javaFiles} file Java</td>
        <td>{run.findingCount}</td>
      </tr>)}{history.length===0&&<tr><td colSpan={6}>Chưa có lượt phân tích.</td></tr>}
      </tbody></table></div>
    </section>
    <section className="panel p10-panel">
      <div className="micro-label">03 / COVERAGE VERIFICATION</div>
      <h2>Đối soát file và rule đã phân tích</h2>
      {!selectedRun&&<p className="p10-muted">Chọn một lượt chạy để xác minh. 0 findings không chứng minh đã phân tích toàn bộ.</p>}
      {coverage&&<>
        <p role="status" className="p10-notice"><strong>{coverage.verification}</strong>
          {' · '+coverage.scannedFiles+'/'+coverage.expectedJavaFiles+' file Java'}
          {' · '+coverage.nonJavaFiles+'/'+coverage.totalSnapshotFiles+' file ngoài Java'}
          {' · '+coverage.executedRules+'/'+coverage.enabledRules+' rule đang bật được chạy'}
        </p>
        <p className="p10-muted">VERIFIED_LIMITED chỉ xác minh đã chạy các heuristic được hỗ trợ trên các file Java được chỉ mục; không phải chứng nhận kiểm thử toàn diện hoặc không có lỗ hổng.</p>
        <div className="p10-grid">
          <div><h3>File manifest</h3><div className="p10-scroll">
            <table className="p10-table"><thead><tr><th>File</th><th>Kết quả</th></tr></thead><tbody>
              {coverage.files.map(item=><tr key={item.path}><td>{item.path}</td><td>{item.status}</td></tr>)}
              {coverage.files.length===0&&<tr><td colSpan={2}>Không có bằng chứng file (run cũ hoặc snapshot không có Java).</td></tr>}
            </tbody></table></div></div>
          <div><h3>Rule manifest</h3><div className="p10-scroll">
            <table className="p10-table"><thead><tr><th>Rule</th><th>Trạng thái</th></tr></thead><tbody>
              {coverage.rules.map(item=><tr key={item.ruleCode}>
                <td>{item.ruleCode} v{item.ruleVersion}</td><td>{item.status}</td>
              </tr>)}
            </tbody></table></div></div>
        </div>
        <h3>Giới hạn / lý do chưa hoàn tất</h3>
        <ul>{coverage.limitations.map(reason=><li key={reason}>{reason}</li>)}</ul>
      </>}
    </section>
    <section className="panel p10-panel">
      <div className="micro-label">04 / EVIDENCE & LIMITATIONS</div>
      <h2>Findings {current?'· '+current.status:''}</h2>
      {current&&<p className="p10-muted">Analyzer {current.analyzerVersion} · Snapshot SHA-256 {current.sourceSha256.slice(0,16)}… · {current.skippedFiles} file Java bỏ qua. Findings chỉ là tín hiệu cần xác minh.</p>}
      <div className="p10-scroll"><table className="p10-table"><thead><tr>
        <th>Rule</th><th>Severity</th><th>Đường dẫn/dòng</th><th>Bằng chứng</th><th>Confidence</th>
      </tr></thead><tbody>{findings.map(item=><tr key={item.id}>
        <td>{item.ruleCode} v{item.ruleVersion}<p>{item.description}</p></td>
        <td>{item.severity}</td><td>{item.path}:{item.lineNumber}</td>
        <td>{item.evidenceKind}</td><td>{item.confidence}</td>
      </tr>)}{findings.length===0&&<tr><td colSpan={5}>
        {selectedRun?'Không có tín hiệu từ các heuristic đã chạy.':'Chọn một lượt phân tích để xem findings.'}
      </td></tr>}</tbody></table></div>
      <p className="p10-muted">Không lưu literal bí mật; không khẳng định lỗ hổng thực tế, business logic correctness hay độ bao phủ đầy đủ.</p>
    </section>
  </main>
}
