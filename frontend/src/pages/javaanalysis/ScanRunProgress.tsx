import { useEffect,useState } from 'react'

export type RunOutcome='success'|'partial'|'error'
export type RunStage='running'|RunOutcome
export type RunEngine='java-ast'|'pmd-java'|'checkstyle'|'semgrep'
export type ScanState={
  engine:RunEngine;scope:string;status:RunStage;startedAt:number;
  finishedAt?:number;detail?:string
}

const engineName:Record<RunEngine,string>={
  'java-ast':'JavaParser AST','pmd-java':'PMD',
  checkstyle:'Checkstyle',semgrep:'Semgrep'
}
const statusText:Record<RunStage,string>={
  running:'Đang phân tích mã nguồn',success:'Đã hoàn thành',
  partial:'Đã kết thúc · Phạm vi chưa đầy đủ',error:'Phân tích không thành công'
}
const formatDuration=(ms:number)=>{
  const secs=Math.max(0,Math.floor(ms/1000))
  return secs>=60?`${Math.floor(secs/60)} phút ${String(secs%60).padStart(2,'0')} giây`
    :secs+' giây'
}

/**
 * Persistent for the lifetime of Java Analysis page. Active server requests may finish
 * after a user switches engine/tab; the parent still receives the completion callback.
 * A progress % is deliberately NOT invented while synchronous scan APIs do not expose it.
 */
export function useScanRunProgress(){
  const [entries,setEntries]=useState<Record<string,ScanState>>({})
  const [clock,setClock]=useState(()=>Date.now())
  const active=Object.values(entries).some(item=>item.status==='running')
  useEffect(()=>{
    if(!active)return
    const timer=window.setInterval(()=>setClock(Date.now()),1000)
    return ()=>window.clearInterval(timer)
  },[active])
  const key=(engine:RunEngine,scope:string)=>scope+'|'+engine
  function start(engine:RunEngine,scope:string){
    setEntries(current=>{
      const id=key(engine,scope)
      if(current[id]?.status==='running')return current
      return {...current,[id]:{engine,scope,status:'running',startedAt:Date.now()}}
    })
  }
  function finish(engine:RunEngine,scope:string,status:RunOutcome,detail?:string){
    setClock(Date.now())
    setEntries(current=>{
      const id=key(engine,scope),previous=current[id]
      if(!previous||previous.status!=='running')return current
      return {...current,[id]:{...previous,status,finishedAt:Date.now(),detail}}
    })
  }
  const get=(engine:RunEngine,scope:string)=>entries[key(engine,scope)]
  const running=(engine:RunEngine,scope:string)=>get(engine,scope)?.status==='running'
  const inScope=(scope:string)=>Object.values(entries).filter(item=>item.scope===scope)
  return {start,finish,get,running,inScope,clock}
}

export function ScanProgress({state,now,compact=false}:{
  state:ScanState|null|undefined;now:number;compact?:boolean
}){
  if(!state)return null
  const pending=state.status==='running'
  const elapsed=Math.max(0,(state.finishedAt??now)-state.startedAt)
  return <div className={'p10-scan-progress p10-scan-progress--'+state.status+
    (compact?' p10-scan-progress--compact':'')}
    role={state.status==='error'?'alert':'status'} aria-live="polite" aria-atomic={false}>
    <div className="p10-scan-progress-header">
      <div className="p10-scan-progress-label">
        <span className={'p10-scan-indicator'+(pending?' is-running':'')} aria-hidden="true"/>
        <strong>{engineName[state.engine]} · {statusText[state.status]}</strong>
      </div>
      <span className="p10-scan-elapsed" aria-live="off">
        {pending?'Đã chạy: ':'Thời gian: '}{formatDuration(elapsed)}
      </span>
    </div>
    <div className={'p10-scan-progress-track'+(pending?' is-indeterminate':'')}
      role="progressbar" aria-label={'Tiến độ '+engineName[state.engine]}
      aria-valuemin={0} aria-valuemax={100}
      aria-valuenow={state.status==='success'?100:undefined}
      aria-valuetext={pending?'Đang xử lý; chưa có tỷ lệ hoàn thành từ máy chủ':
        statusText[state.status]}>
      <div className="p10-scan-progress-fill"/>
    </div>
    {!compact&&<p className="p10-scan-progress-description">
      {pending?'Đang chờ engine trả báo cáo. Máy chủ chưa cung cấp phần trăm theo từng file nên thanh chạy ở chế độ không xác định.'
        :state.detail||'Lượt phân tích đã kết thúc. Xem kết quả để kiểm tra số file và các cảnh báo.'}
    </p>}
  </div>
}
