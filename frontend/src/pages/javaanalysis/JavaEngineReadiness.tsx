import { useEffect,useState } from 'react'
import { isUuid } from '../../features/iam/api/iam'
import { EngineActivationGuide } from './EngineActivationGuide'
import { capabilities,pmdConfig,sourceEngineConfig,type JavaEngineCapabilities } from '../../features/javaanalysis/api/javaAnalysis'

const statusLabel={
  IMPLEMENTED_LIMITED:'Có thể chạy · Giới hạn',
  EXPERIMENTAL_OPT_IN:'Thử nghiệm · Cần cấu hình',
  NOT_INTEGRATED:'Chưa tích hợp',
  FUTURE_PHASE:'Giai đoạn sau'
}
export function JavaEngineReadiness({org,project}:{org:string;project:string}){
  const [data,setData]=useState<JavaEngineCapabilities|null>(null)
  const [error,setError]=useState('')
  const [workerReady,setWorkerReady]=useState<Record<string,boolean>>({})
  const [loading,setLoading]=useState(false)
  useEffect(()=>{
    const controller=new AbortController()
    setData(null);setError('');setWorkerReady({})
    if(!isUuid(org)||!isUuid(project))return
    setLoading(true)
    Promise.all([capabilities(org,project,controller.signal),
      pmdConfig(org,project,controller.signal),
      sourceEngineConfig(org,project,'checkstyle',controller.signal),
      sourceEngineConfig(org,project,'semgrep',controller.signal)])
      .then(([result,pmd,checkstyle,semgrep])=>{
        if(controller.signal.aborted)return
        setData(result)
        setWorkerReady({'pmd-java':pmd.ready,checkstyle:checkstyle.ready,semgrep:semgrep.ready})
      }).catch(reason=>{
      if(!controller.signal.aborted)setError(
        reason instanceof Error?reason.message:'Không tải được năng lực engine.')
    }).finally(()=>{if(!controller.signal.aborted)setLoading(false)})
    return ()=>controller.abort()
  },[org,project])
  const active=data?.engines.filter(item=>item.status==='IMPLEMENTED_LIMITED')??[]
  const pending=data?.engines.filter(item=>item.status==='NOT_INTEGRATED')??[]
  const experimental=data?.engines.filter(item=>item.status==='EXPERIMENTAL_OPT_IN')??[]
  return <section id="p10-engines" className="panel p10-engine-readiness"
    aria-labelledby="p10-engine-title">
    <div className="p10-section-head"><div>
      <span className="micro-label">NĂNG LỰC PHÂN TÍCH / ENGINE READINESS</span>
      <h2 id="p10-engine-title">Hệ thống thực sự kiểm tra được những gì?</h2>
      <p>Phân biệt engine đang hoạt động với engine chưa triển khai. Không đồng nhất
        “đã quét file” với “đã phân tích Java chuyên sâu”.</p>
    </div><span className="p10-tag p10-tag--warn">Deep Scan chưa sẵn sàng</span></div>
    {!isUuid(org)||!isUuid(project)?
      <div className="p10-empty">Chọn dự án để tải thông tin năng lực phân tích.</div>:
      loading?<div className="p10-empty">Đang kiểm tra năng lực engine…</div>:
      error?<div className="p10-alert" role="alert">{error}. Chưa thể xác minh năng lực phân tích.</div>:
      !data?<div className="p10-empty">Chưa có dữ liệu trạng thái engine.</div>:
      <>
        <div className="p10-engine-banner">
          <strong>{active.length} engine đang có</strong>
          <span>{experimental.length} engine thử nghiệm · {pending.length} engine chưa tích hợp</span>
          <small>Trạng thái hiện tại: {data.scanReadiness==='AST_ONLY'
            ?'Chỉ AST bước đầu; chưa phải Deep Scan':data.scanReadiness}</small>
        </div>
        <div className="p10-engine-grid">
          {data.engines.map(engine=><article className="p10-engine-item" key={engine.id}>
            <div className="p10-engine-item-top">
              <strong>{engine.name}</strong>
              <span className={'p10-tag '+(engine.status==='IMPLEMENTED_LIMITED'
                ||workerReady[engine.id]?'p10-tag--ok':engine.status==='EXPERIMENTAL_OPT_IN'
                  ?'p10-tag--warn':'p10-tag--muted')}>
                {workerReady[engine.id]?'Worker sẵn sàng · Chưa nghiệm thu Deep Scan':
                  statusLabel[engine.status]}</span>
            </div>
            <p>{engine.limitation}</p>
            <small>{engine.phase} · {engine.requiresBuild===true
              ?'Cần bản biên dịch được cấp phép':engine.input}</small>
            <EngineActivationGuide engine={engine}/>
          </article>)}
        </div>
        <p className="p10-engine-note">Để được đánh giá toàn diện, cần engine bảo mật
          theo luồng dữ liệu, phân tích bytecode, kiểm tra kiến trúc và đối soát
          dependency. Công cụ chưa tích hợp tuyệt đối không được tính vào tỷ lệ hoàn thành.</p>
      </>}
  </section>
}
