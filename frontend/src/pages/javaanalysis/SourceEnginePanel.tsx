import { useEffect,useState } from 'react'
import { isUuid } from '../../features/iam/api/iam'
import * as api from '../../features/javaanalysis/api/javaAnalysis'
import type { SourceEngineId,SourceEngineConfig,SourceEngineRun,SourceEngineFinding }
  from '../../features/javaanalysis/api/javaAnalysis'

const names:Record<SourceEngineId,string>={
  checkstyle:'Checkstyle – Chuẩn coding convention',
  semgrep:'Semgrep – Phát hiện dấu hiệu bảo mật'
}
export function SourceEnginePanel({engine,org,project,snapshot,javaCount}:{
  engine:SourceEngineId;org:string;project:string;snapshot:string;javaCount:number
}){
  const [config,setConfig]=useState<SourceEngineConfig|null>(null)
  const [history,setHistory]=useState<SourceEngineRun[]>([])
  const [runId,setRunId]=useState('')
  const [findings,setFindings]=useState<SourceEngineFinding[]>([])
  const [loading,setLoading]=useState(false)
  const [running,setRunning]=useState(false)
  const [error,setError]=useState('')
  const [notice,setNotice]=useState('')
  const active=isUuid(org)&&isUuid(project)
  useEffect(()=>{
    const controller=new AbortController()
    setConfig(null);setHistory([]);setRunId('');setError('')
    if(!active)return
    setLoading(true)
    Promise.all([api.sourceEngineConfig(org,project,engine,controller.signal),
      api.sourceEngineRuns(org,project,engine,controller.signal)])
      .then(([state,runs])=>{
        if(controller.signal.aborted)return
        setConfig(state);setHistory(runs)
      }).catch(err=>{
        if(!controller.signal.aborted)setError(err instanceof Error?err.message:String(err))
      }).finally(()=>{if(!controller.signal.aborted)setLoading(false)})
    return ()=>controller.abort()
  },[org,project,engine,active])
  useEffect(()=>{
    setRunId(history.find(run=>run.snapshotId===snapshot)?.id||'')
  },[history,snapshot])
  useEffect(()=>{
    const controller=new AbortController()
    setFindings([])
    if(!runId||!active)return
    api.sourceEngineFindings(org,project,engine,runId,controller.signal)
      .then(items=>{if(!controller.signal.aborted)setFindings(items)})
      .catch(err=>{if(!controller.signal.aborted)setError(String(err))})
    return ()=>controller.abort()
  },[engine,org,project,runId,active])
  async function scan(){
    if(!config?.ready||javaCount===0||!isUuid(snapshot)||running)return
    setRunning(true);setError('');setNotice('')
    try{
      const result=await api.startSourceEngine(org,project,engine,snapshot)
      setHistory(prev=>[result,...prev]);setRunId(result.id)
      setNotice(result.status==='SUCCEEDED'?'Đã nhận báo cáo thực tế của engine.':
        'Engine chưa quét thành công: '+(result.failureReason||result.status))
    }catch(e){setError(e instanceof Error?e.message:String(e))}
    finally{setRunning(false)}
  }
  const chosen=history.find(item=>item.id===runId)
  return <section id={'p10-'+engine} className="panel p10-pmd" aria-labelledby={'p10-'+engine+'-title'}>
    <div className="p10-section-head"><div>
      <span className="micro-label">P10.2 / SOURCE-ONLY ENGINE</span>
      <h2 id={'p10-'+engine+'-title'}>{names[engine]}</h2>
      <p>{engine==='checkstyle'?
        'Đối chiếu chuẩn định dạng, naming, import và cấu trúc Java. Không xác minh bảo mật.':
        'Kiểm tra quy tắc Java bảo mật cục bộ, không gửi source ra Internet; chưa có phân tích liên file phiên bản thương mại.'}</p>
    </div><span className={'p10-tag '+(config?.ready?'p10-tag--ok':'p10-tag--warn')}>
      {config?.ready?'Sẵn sàng chạy':'Chưa đủ điều kiện'}</span></div>
    <div className="p10-pmd-toolbar">
      <div className="p10-readiness">
        <strong>{loading?'Đang xác minh Docker…':config?.ready?'Engine đã cấu hình':
          'Không thể chạy engine'}</strong>
        <small>{config?.ready?config.limitation:
          config?.nextStep||'Kiểm tra kết nối backend và quyền truy cập Project.'}</small>
        {config&&!config.ready&&<small>Mã nguyên nhân: {config.reasonCode}</small>}
        {javaCount===0&&<small>Snapshot P07 chưa có file Java để quét.</small>}
      </div>
      <button type="button" className="p10-primary"
        disabled={!config?.ready||javaCount===0||!isUuid(snapshot)||running}
        onClick={()=>void scan()}>{running?'Đang quét mã nguồn…':'Chạy '+names[engine].split(' – ')[0]}</button>
    </div>
    {error&&<p className="p10-alert" role="alert">{error}</p>}
    {notice&&<p className="p10-pmd-notice" role="status">{notice}</p>}
    <div className="p10-pmd-history">
      <label htmlFor={'p10-'+engine+'-history'}>Lịch sử quét của snapshot</label>
      <select id={'p10-'+engine+'-history'} value={runId} onChange={e=>setRunId(e.target.value)}>
        <option value="">Chưa chọn lượt phân tích</option>
        {history.filter(item=>item.snapshotId===snapshot).map(item=>
          <option key={item.id} value={item.id}>
            {new Date(item.createdAt).toLocaleString('vi-VN')} · {item.status} · {item.findingCount} findings
          </option>)}
      </select>
    </div>
    {chosen&&<>
      <div className="p10-pmd-summary">
        <strong>Trạng thái: {chosen.status}</strong>
        <span>{chosen.findingCount} tín hiệu · {chosen.evidenceFiles}/{chosen.javaFiles} file được nêu trong báo cáo</span>
        <small>{chosen.engineVersion} · {chosen.failureReason||'Không ghi nhận lỗi worker'}</small>
        <p>Đây là số file có bằng chứng từ báo cáo, KHÔNG phải chứng nhận toàn bộ mã Java đã được phân tích.</p>
      </div>
      <div className="p10-table-scroll"><table className="p10-table">
        <thead><tr><th>Quy tắc</th><th>Độ ưu tiên</th><th>File và dòng</th><th>Gợi ý</th></tr></thead>
        <tbody>{findings.map(item=><tr key={item.id}>
          <td><strong>{item.ruleCode}</strong></td>
          <td>{item.priority}/5</td><td><code>{item.path}:{item.lineNumber}</code></td>
          <td>{item.description}</td>
        </tr>)}
        {findings.length===0&&<tr><td colSpan={4}>
          Không có tín hiệu trong báo cáo này. Kết quả không chứng minh mã nguồn an toàn.
        </td></tr>}</tbody>
      </table></div>
    </>}
  </section>
}
