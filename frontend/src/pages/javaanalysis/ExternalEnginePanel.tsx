import { useEffect,useState } from 'react'
import { isUuid } from '../../features/iam/api/iam'
import * as api from '../../features/javaanalysis/api/javaAnalysis'
import type {ExternalEngineId,ExternalEngineConfig,ExternalEngineRun,
  ExternalEngineFinding} from '../../features/javaanalysis/api/javaAnalysis'

export function ExternalEnginePanel({engine,org,project,snapshot}:{
  engine:ExternalEngineId;org:string;project:string;snapshot:string
}){
  const [config,setConfig]=useState<ExternalEngineConfig|null>(null)
  const [runs,setRuns]=useState<ExternalEngineRun[]>([])
  const [selected,setSelected]=useState('')
  const [findings,setFindings]=useState<ExternalEngineFinding[]>([])
  const [busy,setBusy]=useState(false)
  const [error,setError]=useState('')
  const [message,setMessage]=useState('')
  const [file,setFile]=useState<File|null>(null)
  const active=isUuid(org)&&isUuid(project)
  useEffect(()=>{
    const abort=new AbortController()
    setConfig(null);setRuns([]);setSelected('');setFindings([]);setError('')
    if(!active)return
    Promise.all([api.externalEngineConfig(org,project,engine,abort.signal),
      api.externalEngineRuns(org,project,engine,abort.signal)])
      .then(([state,history])=>{
        if(abort.signal.aborted)return
        setConfig(state);setRuns(history)
        setSelected(history.find(run=>run.snapshotId===snapshot)?.id||'')
      }).catch(err=>{if(!abort.signal.aborted)setError(String(err))})
    return ()=>abort.abort()
  },[active,org,project,engine])
  useEffect(()=>{
    setSelected(runs.find(run=>run.snapshotId===snapshot)?.id||'')
  },[snapshot,runs])
  useEffect(()=>{
    const abort=new AbortController()
    setFindings([])
    if(!selected||!active)return
    api.externalEngineFindings(org,project,engine,selected,abort.signal)
      .then(items=>{if(!abort.signal.aborted)setFindings(items)})
      .catch(err=>{if(!abort.signal.aborted)setError(String(err))})
    return ()=>abort.abort()
  },[active,org,project,engine,selected])
  async function execute(){
    if(!active||!isUuid(snapshot)||!config?.ready||busy)return
    setError('');setMessage('');setBusy(true)
    try{
      let run:ExternalEngineRun
      if(engine==='sonarqube')run=await api.syncSonarQube(org,project,snapshot)
      else{
        if(!file)throw new Error('Chọn báo cáo JSON từ OWASP Dependency-Check.')
        if(file.size>2_000_000)throw new Error('Báo cáo vượt giới hạn 2 MB.')
        run=await api.importDependencyCheck(org,project,snapshot,await file.text())
      }
      setRuns(current=>[run,...current]);setSelected(run.id)
      setMessage('Đã ghi nhận bằng chứng ngoài. Chưa xác minh độ bao phủ snapshot.')
    }catch(err){setError(err instanceof Error?err.message:String(err))}
    finally{setBusy(false)}
  }
  const sonar=engine==='sonarqube'
  const enabled=Boolean(config?.ready&&isUuid(snapshot)&&active)
  return <section className="panel p10-source-card" aria-label={sonar?'SonarQube Java':'OWASP Dependency-Check'}>
    <div className="p10-source-top">
      <h3>{sonar?'SonarQube Java':'OWASP Dependency-Check'}</h3>
      <span className="p10-tag p10-tag--warn">External evidence · Chưa xác minh</span>
      <p>{sonar?'Đồng bộ issues từ SonarQube Server đã chạy phân tích ngoài hệ thống.'
        :'Nhập kết quả CVE JSON từ lần chạy OWASP Dependency-Check bên ngoài.'}</p>
    </div>
    <p className="p10-source-explanation">{config?.limitation||
      'Đang tải khả năng tích hợp.'}</p>
    {!config?.ready&&<p role="status">{config?.reason||'Chưa cấu hình'}</p>}
    {!sonar&&<label className="p10-source-history-label">
      Báo cáo Dependency-Check (.json)
      <input type="file" accept=".json,application/json"
        onChange={e=>setFile(e.target.files?.[0]||null)}/>
    </label>}
    <button type="button" className="p10-primary p10-source-run"
      disabled={!enabled||busy||(!sonar&&!file)} onClick={()=>void execute()}>
      {busy?'Đang tiếp nhận…':sonar?'Đồng bộ SonarQube':'Nhập báo cáo Dependency-Check'}
    </button>
    {error&&<p role="alert" className="p10-source-feedback p10-source-feedback--error">{error}</p>}
    {message&&<p role="status" className="p10-source-feedback">{message}</p>}
    <details className="p10-source-details">
      <summary>Chi tiết, kết quả và lịch sử</summary>
      <div className="p10-source-detail-body">
        <label htmlFor={'external-'+engine}>Lượt tiếp nhận</label>
        <select id={'external-'+engine} value={selected}
          onChange={e=>setSelected(e.target.value)}>
          <option value="">Chưa có lượt được chọn</option>
          {runs.filter(run=>run.snapshotId===snapshot).map(run=>
            <option key={run.id} value={run.id}>
              {new Date(run.createdAt).toLocaleString('vi-VN')} · {run.findingCount} tín hiệu
            </option>)}
        </select>
        <p>Chỉ hiển thị findings của báo cáo ngoài. Không cộng vào số file Java đã quét.</p>
        <div className="p10-table-scroll"><table className="p10-table">
          <thead><tr><th>Rule / CVE</th><th>Mức độ</th><th>Thành phần</th></tr></thead>
          <tbody>{findings.slice(0,100).map((item,i)=><tr key={i}>
            <td><strong>{item.rule}</strong></td><td>{item.severity}</td>
            <td><code>{item.path}</code></td>
          </tr>)}
          {findings.length===0&&<tr><td colSpan={3}>
            Chưa có findings; không có nghĩa hệ thống an toàn.
          </td></tr>}</tbody>
        </table></div>
        {findings.length>100&&<p>Hiển thị 100/{findings.length} findings đầu tiên.</p>}
      </div>
    </details>
  </section>
}
