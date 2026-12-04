import { useEffect,useState } from 'react'
import * as api from '../../features/javaanalysis/api/javaAnalysis'
import { isUuid } from '../../features/iam/api/iam'
import type { PmdConfig,PmdRun,PmdFinding } from '../../features/javaanalysis/api/javaAnalysis'

export function PmdEnginePanel({org,project,snapshot,javaCount,onRunComplete,
  scanRunning=false,onScanStart,onScanFinish}:{
  org:string;project:string;snapshot:string;javaCount:number;onRunComplete?:()=>void;
  scanRunning?:boolean;onScanStart?:()=>void;
  onScanFinish?:(outcome:'success'|'error',detail:string)=>void
}){
  const [config,setConfig]=useState<PmdConfig|null>(null)
  const [runs,setRuns]=useState<PmdRun[]>([])
  const [selected,setSelected]=useState('')
  const [items,setItems]=useState<PmdFinding[]>([])
  const [busy,setBusy]=useState(false)
  const [loading,setLoading]=useState(false)
  const [error,setError]=useState('')
  const [notice,setNotice]=useState('')
  const ready=isUuid(org)&&isUuid(project)
  useEffect(()=>{
    const controller=new AbortController()
    setConfig(null);setRuns([]);setSelected('');setItems([]);setError('')
    if(!ready)return
    setLoading(true)
    Promise.all([api.pmdConfig(org,project,controller.signal),
      api.pmdRuns(org,project,controller.signal)]).then(([c,h])=>{
        if(controller.signal.aborted)return
        setConfig(c);setRuns(h)
        setSelected(h.find(run=>run.snapshotId===snapshot)?.id||'')
      }).catch(e=>{if(!controller.signal.aborted)setError(String(e))})
      .finally(()=>{if(!controller.signal.aborted)setLoading(false)})
    return ()=>controller.abort()
  },[org,project,ready])
  useEffect(()=>{
    setSelected(runs.find(run=>run.snapshotId===snapshot)?.id||'')
  },[snapshot,runs])
  useEffect(()=>{
    const controller=new AbortController()
    setItems([])
    if(!selected||!ready)return
    api.pmdFindings(org,project,selected,controller.signal)
      .then(rows=>{if(!controller.signal.aborted)setItems(rows)})
      .catch(e=>{if(!controller.signal.aborted)setError(String(e))})
    return ()=>controller.abort()
  },[org,project,selected,ready])
  async function start(){
    if(!ready||!isUuid(snapshot)||!config?.ready||busy||scanRunning||javaCount===0)return
    setBusy(true);setError('');setNotice('');onScanStart?.()
    try{
      const run=await api.startPmd(org,project,snapshot)
      setRuns(prev=>[run,...prev])
      setSelected(run.id)
      onScanFinish?.(run.status==='SUCCEEDED'?'success':'error',
        run.status==='SUCCEEDED'?'PMD đã trả báo cáo: '+run.findingCount+' tín hiệu.':
          run.errorReason||'Engine kết thúc với trạng thái '+run.status)
      onRunComplete?.()
      setNotice(run.status==='SUCCEEDED'
        ?'PMD đã trả báo cáo. Kiểm tra số file được ghi nhận và findings phía dưới.'
        :'PMD không hoàn tất: '+(run.errorReason||run.status))
    }catch(e){
      const message=e instanceof Error?e.message:String(e)
      setError(message);onScanFinish?.('error',message)
    }
    finally{setBusy(false)}
  }
  const run=runs.find(item=>item.id===selected)
  return <section id="p10-pmd" className="panel p10-pmd" aria-labelledby="p10-pmd-title">
    <div className="p10-section-head"><div>
      <span className="micro-label">P10.2 / DEEPER SOURCE RULES</span>
      <h2 id="p10-pmd-title">PMD · Phân tích mã nguồn</h2>
      <p>Phát hiện lỗi lập trình, thiết kế, hiệu năng và các tín hiệu bảo mật.</p>
    </div><span className={'p10-tag '+(config?.enabled?'p10-tag--ok':'p10-tag--warn')}>
      {config?.ready?'Sẵn sàng chạy':config?.enabled?'Docker chưa sẵn sàng':'Chưa cấu hình worker'}</span></div>
    {loading?<p className="p10-muted">Đang kiểm tra worker…</p>:
      <div className="p10-pmd-toolbar">
        <div className="p10-readiness">
          <strong>{config?.ready?'PMD Docker đã sẵn sàng':'PMD chưa sẵn sàng'}</strong>
          <small>{config?.ready
            ?'Docker đang hoạt động, PMD image đã được xác minh. Có thể chạy lượt thử nghiệm.'
            :config?.nextStep||'Chưa kiểm tra được trạng thái PMD. Xem cấu hình backend.'}</small>
        </div>
        <button type="button" className="p10-primary" disabled={!config?.enabled||
          !config?.ready||!isUuid(snapshot)||javaCount===0||busy||scanRunning} onClick={()=>void start()}>
          {busy?'Đang chạy PMD…':'Phân tích bằng PMD'}
        </button>
      </div>}
    {javaCount===0&&isUuid(snapshot)&&<p className="p10-alert" role="status">
      Snapshot đang chọn không có file Java trong chỉ mục P07. Hãy tải một dự án Java
      hoặc file P10GoldenFixture.java, lập chỉ mục, rồi chọn snapshot đó để thử PMD.
    </p>}
    {error&&<p className="p10-alert" role="alert">{error}</p>}
    {notice&&<p className="p10-pmd-notice" role="status">{notice}</p>}
    {run&&<div className="p10-pmd-summary">
      <strong>{run.status==='SUCCEEDED'?'PMD hoàn thành lệnh quét':
        run.status==='TIMED_OUT'?'PMD quá thời gian':'PMD không thành công'}</strong>
      <span>{run.findingCount} tín hiệu · {run.examinedFiles}/{run.javaFiles} file được báo cáo</span>
      <small>Engine: PMD {run.engineVersion} · {new Date(run.createdAt).toLocaleString('vi-VN')}</small>
      <p>Chưa được công nhận hoàn tất Deep Scan của P10.</p>
    </div>}
    <details className="p10-pmd-report">
      <summary>Lịch sử và các cảnh báo PMD {run?'· '+run.findingCount+' tín hiệu':''}</summary>
    <div className="p10-pmd-history">
      <label htmlFor="p10-pmd-run">Lịch sử PMD của snapshot đang chọn</label>
      <select id="p10-pmd-run" value={selected} onChange={e=>setSelected(e.target.value)}>
        <option value="">Chọn lượt PMD</option>
        {runs.filter(item=>item.snapshotId===snapshot).map(item=>
          <option value={item.id} key={item.id}>
            {new Date(item.createdAt).toLocaleString('vi-VN')} · {item.status} · {item.findingCount} findings
          </option>)}
      </select>
    </div>
    {run&&<div className="p10-table-scroll"><table className="p10-table">
      <thead><tr><th>Quy tắc PMD</th><th>Ưu tiên</th><th>Đường dẫn và dòng</th><th>Giải thích</th></tr></thead>
      <tbody>{items.map(item=><tr key={item.id}>
        <td><strong>{item.ruleCode}</strong></td><td>{item.priority}/5</td>
        <td><code>{item.path}:{item.lineNumber}</code></td><td>{item.description}</td>
      </tr>)}{items.length===0&&<tr><td colSpan={4}>
        Không có finding trong báo cáo đã chọn; điều này không chứng minh mã nguồn an toàn.
      </td></tr>}</tbody>
    </table></div>}
    </details>
  </section>
}
