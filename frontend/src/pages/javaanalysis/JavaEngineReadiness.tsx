import { useEffect,useState } from 'react'
import { isUuid } from '../../features/iam/api/iam'
import {
  capabilities,pmdConfig,sourceEngineConfig,externalEngineConfig,
  type EngineCapability,type JavaEngineCapabilities
} from '../../features/javaanalysis/api/javaAnalysis'

const statusLabel={
  IMPLEMENTED_LIMITED:'Đang hoạt động · Giới hạn',
  EXPERIMENTAL_OPT_IN:'Thử nghiệm · Cần cấu hình',
  NOT_INTEGRATED:'Chưa tích hợp',
  FUTURE_PHASE:'Giai đoạn sau'
}
const engineBrief:Record<string,string>={
  'java-ast':'Cấu trúc Java cơ bản',
  'pmd-java':'Logic, thiết kế và hiệu năng',
  checkstyle:'Quy ước và định dạng',
  semgrep:'Dấu hiệu bảo mật',
  spotbugs:'Phân tích bytecode',
  'find-security-bugs':'Kiểm tra bảo mật bytecode',
  codeql:'Luồng dữ liệu liên phương thức',
  sonarqube:'Chất lượng và Quality Gate',
  openrewrite:'Refactor có kiểm duyệt',
  'dependency-check':'Rủi ro thư viện (P15)',
  cyclonedx:'Thành phần phần mềm (P15)'
}
type Props={
  org:string;project:string;refreshToken?:number;selectedId:string;
  onSelect:(engine:EngineCapability)=>void
}
export function JavaEngineReadiness({org,project,refreshToken,selectedId,onSelect}:Props){
  const [data,setData]=useState<JavaEngineCapabilities|null>(null)
  const [error,setError]=useState('')
  const [workerReady,setWorkerReady]=useState<Record<string,boolean>>({})
  const [loading,setLoading]=useState(false)
  useEffect(()=>{
    const controller=new AbortController()
    setData(null);setError('');setWorkerReady({})
    if(!isUuid(org)||!isUuid(project)){setLoading(false);return}
    setLoading(true)
    // An unavailable optional worker must not hide the capabilities inventory.
    capabilities(org,project,controller.signal).then(result=>{
      if(!controller.signal.aborted)setData(result)
    })
      .catch(reason=>{
        if(!controller.signal.aborted)setError(reason instanceof Error
          ?reason.message:'Không tải được danh sách engine.')
      }).finally(()=>{if(!controller.signal.aborted)setLoading(false)})
    Promise.allSettled([
      pmdConfig(org,project,controller.signal),
      sourceEngineConfig(org,project,'checkstyle',controller.signal),
      sourceEngineConfig(org,project,'semgrep',controller.signal),
      externalEngineConfig(org,project,'sonarqube',controller.signal),
      externalEngineConfig(org,project,'dependency-check',controller.signal)
    ]).then(results=>{
      if(controller.signal.aborted)return
      setWorkerReady({
        'pmd-java':results[0].status==='fulfilled'&&results[0].value.ready,
        checkstyle:results[1].status==='fulfilled'&&results[1].value.ready,
        semgrep:results[2].status==='fulfilled'&&results[2].value.ready,
        sonarqube:results[3].status==='fulfilled'&&results[3].value.ready,
        'dependency-check':results[4].status==='fulfilled'&&results[4].value.ready
      })
    })
    return ()=>controller.abort()
  },[org,project,refreshToken])

  const selectable=(data?.engines??[]).filter(engine=>
    engine.status==='IMPLEMENTED_LIMITED'||engine.status==='EXPERIMENTAL_OPT_IN')
  const unavailable=(data?.engines??[]).filter(engine=>
    engine.status==='NOT_INTEGRATED'||engine.status==='FUTURE_PHASE')
  function toolButton(engine:EngineCapability){
    const selected=selectedId===engine.id
    const available=engine.status==='IMPLEMENTED_LIMITED'||Boolean(workerReady[engine.id])
    return <button type="button" className={'p10-tool-choice'+(selected?' is-selected':'')}
      key={engine.id} onClick={()=>onSelect(engine)}
      aria-pressed={selected} aria-controls="p10-tool-detail" title={engine.limitation}>
      <span className="p10-tool-choice-main">
        <strong>{engine.name}</strong>
        <small>{engineBrief[engine.id]||engine.input}</small>
      </span>
      <span className="p10-tool-choice-right">
        <span className={'p10-tool-status '+(available?'is-ready':
          engine.status==='NOT_INTEGRATED'||engine.status==='FUTURE_PHASE'?'is-muted':'is-warning')}>
          {available?'Sẵn sàng':statusLabel[engine.status]}</span>
        <span className="p10-tool-arrow" aria-hidden="true">›</span>
      </span>
    </button>
  }
  return <aside id="p10-engines" className="p10-tool-sidebar"
    aria-label="Trạng thái và lựa chọn công cụ phân tích">
    <div className="p10-tool-sidebar-head">
      <div>
        <span className="micro-label">ANALYSIS ENGINES</span>
        <h2>Chọn công cụ</h2>
      </div>
      <span className="p10-tool-sidebar-count">{selectable.length} có thể cấu hình</span>
    </div>
    {!isUuid(org)||!isUuid(project)?
      <p className="p10-tool-placeholder">Chọn dự án tại JavaParser AST để tải công cụ.</p>:
      loading?<p className="p10-tool-placeholder">Đang tải trạng thái engine…</p>:
      error?<div className="p10-alert" role="alert">{error}</div>:
      !data?<p className="p10-tool-placeholder">Chưa có trạng thái engine.</p>:
      <>
        <div className="p10-tool-choices" aria-label="Công cụ hiện có">
          {selectable.map(toolButton)}
        </div>
        <details className="p10-tool-unavailable" open={unavailable.some(item=>item.id===selectedId)}>
          <summary>{unavailable.length} công cụ chưa sẵn sàng <span aria-hidden="true">⌄</span></summary>
          <div className="p10-tool-choices">{unavailable.map(toolButton)}</div>
        </details>
        <p className="p10-tool-footnote">Deep Scan chưa sẵn sàng.
          Chọn công cụ để xem điều kiện và sử dụng; chỉ công cụ được chọn hiển thị.</p>
      </>}
  </aside>
}
