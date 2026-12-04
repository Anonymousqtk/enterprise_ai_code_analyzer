import { useEffect,useState } from 'react'
import { isUuid } from '../../features/iam/api/iam'
import * as api from '../../features/javaanalysis/api/javaAnalysis'
import type { SourceEngineId,SourceEngineConfig,SourceEngineRun,SourceEngineFinding }
  from '../../features/javaanalysis/api/javaAnalysis'

const names:Record<SourceEngineId,string>={
  checkstyle:'Checkstyle – Chuẩn coding convention',
  semgrep:'Semgrep – Phát hiện dấu hiệu bảo mật'
}
export function SourceEnginePanel({engine,org,project,snapshot,javaCount,onRunComplete,
  scanRunning=false,onScanStart,onScanFinish}:{
  engine:SourceEngineId;org:string;project:string;snapshot:string;javaCount:number;onRunComplete?:()=>void;
  scanRunning?:boolean;onScanStart?:()=>void;
  onScanFinish?:(outcome:'success'|'error',detail:string)=>void
}){
  const [config,setConfig]=useState<SourceEngineConfig|null>(null)
  const [history,setHistory]=useState<SourceEngineRun[]>([])
  const [runId,setRunId]=useState('')
  const [findings,setFindings]=useState<SourceEngineFinding[]>([])
  const [loading,setLoading]=useState(false)
  const [running,setRunning]=useState(false)
  const [error,setError]=useState('')
  const [notice,setNotice]=useState('')
  const [visibleCount,setVisibleCount]=useState(25)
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
    setVisibleCount(25)
    setFindings([])
    if(!runId||!active)return
    api.sourceEngineFindings(org,project,engine,runId,controller.signal)
      .then(items=>{if(!controller.signal.aborted)setFindings(items)})
      .catch(err=>{if(!controller.signal.aborted)setError(String(err))})
    return ()=>controller.abort()
  },[engine,org,project,runId,active])
  async function scan(){
    if(!config?.ready||javaCount===0||!isUuid(snapshot)||running||scanRunning)return
    setRunning(true);setError('');setNotice('');onScanStart?.()
    try{
      const result=await api.startSourceEngine(org,project,engine,snapshot)
      setHistory(prev=>[result,...prev]);setRunId(result.id)
      onScanFinish?.(result.status==='SUCCEEDED'?'success':'error',
        result.status==='SUCCEEDED'?'Báo cáo có '+result.findingCount+' tín hiệu.':
          (result.failureReason&&errors[result.failureReason])||
            'Engine kết thúc với trạng thái '+result.status)
      onRunComplete?.()
      setNotice(result.status==='SUCCEEDED'?'Đã nhận báo cáo thực tế của engine.':
        'Chưa thể hoàn tất: '+((result.failureReason&&errors[result.failureReason])||
          result.failureReason||result.status))
    }catch(e){
      const message=e instanceof Error?e.message:String(e)
      setError(message);onScanFinish?.('error',message)
    }
    finally{setRunning(false)}
  }
  const chosen=history.find(item=>item.id===runId)
  const isReady=Boolean(config?.ready&&javaCount>0&&isUuid(snapshot))
  const statusText=loading?'Đang kiểm tra':config?.ready
    ?javaCount>0?'Sẵn sàng':'Thiếu mã Java'
    :config?.reasonCode==='DISABLED'?'Chưa bật'
    :config?.reasonCode==='IMAGE_NOT_LOCAL'?'Thiếu Docker image':'Cần cấu hình'
  const latest=history.find(item=>item.snapshotId===snapshot)
  const errors:Record<string,string>={
    INVALID_ENGINE_REPORT:'Lượt chạy cũ gặp lỗi xử lý báo cáo; hãy chạy lại bằng backend mới.',
    CHECKSTYLE_REPORT_INVALID:'Báo cáo Checkstyle không vượt qua bước kiểm tra định dạng. Hãy kiểm tra engine và cấu hình.',
    REPORT_FINDING_INVALID:'Lượt quét cũ có finding không hợp lệ. Hãy cập nhật backend và chạy lượt mới.',
    CHECKSTYLE_RULE_INVALID:'Checkstyle trả tên quy tắc không hợp lệ; cần kiểm tra cấu hình rules hoặc phiên bản JAR.',
    SEMGREP_RULE_INVALID:'Semgrep trả mã quy tắc không hợp lệ; cần kiểm tra bộ local rules.',
    SEMGREP_LINE_INVALID:'Semgrep trả cảnh báo thiếu số dòng hợp lệ trong báo cáo JSON.',
    SEMGREP_COVERAGE_MISSING:'Semgrep không cung cấp danh sách file đã quét trong báo cáo.',
    SEMGREP_COVERAGE_INVALID:'Danh sách file Semgrep đã quét sai định dạng.',
    SEMGREP_COVERAGE_INCOMPLETE:'Semgrep chưa xác nhận quét đủ các file Java trong snapshot; không thể công nhận hoàn tất.',
    SEMGREP_FINDING_UNSCANNED:'Semgrep trả finding cho file không có trong danh sách đã quét.',
    SEMGREP_JSON_MALFORMED:'Semgrep không xuất JSON hợp lệ. Kiểm tra phiên bản image và lỗi thực thi.',
    SEMGREP_SCHEMA_INVALID:'Báo cáo Semgrep thiếu cấu trúc results/errors theo hợp đồng.',
    SEMGREP_SCAN_ERRORS:'Semgrep trả về lỗi trong quá trình phân tích. Kiểm tra rules cục bộ và Java source.',
    SEMGREP_REPORT_INVALID:'Báo cáo Semgrep không thể chuẩn hóa; kiểm tra phiên bản engine.',
    SEMGREP_ENGINE_EXIT_1:'Semgrep kết thúc không thành công (exit 1); kiểm tra cấu hình và Docker.',
    CHECKSTYLE_XML_MISSING:'Checkstyle không trả báo cáo XML hợp lệ. Kiểm tra JAR và Docker.',
    CHECKSTYLE_UNEXPECTED_STDOUT:'Kết quả Checkstyle có dữ liệu ngoài báo cáo XML chuẩn.',
    CHECKSTYLE_XML_MALFORMED:'Báo cáo Checkstyle không đọc được. Cần kiểm tra cấu hình JAR.',
    CHECKSTYLE_EXIT_COUNT_MISMATCH:'Số lỗi trong báo cáo không khớp mã kết thúc Checkstyle.',
    CHECKSTYLE_ERROR_COUNT_MISMATCH:'Tổng số lỗi của Checkstyle không khớp nội dung XML.',
    REPORT_TOO_MANY_FINDINGS:'Số cảnh báo vượt giới hạn 5.000; chưa thể xác nhận quét hoàn tất.',
    REPORT_TOO_LARGE:'Báo cáo quá lớn (giới hạn 8 MB); cần chia đợt phân tích.',
    REPORT_UNKNOWN_FILE:'Checkstyle báo file không khớp snapshot Java đã chọn.',
    CHECKSTYLE_LINE_INVALID:'Checkstyle trả về số dòng sai định dạng.',
    ENGINE_EXIT_1:'Engine trả lỗi thực thi; kiểm tra image và cấu hình worker.'
  }
  return <section id={'p10-'+engine} className="panel p10-source-card"
    aria-labelledby={'p10-'+engine+'-title'}>
    <div className="p10-source-top">
      <div className="p10-source-heading">
        <h3 id={'p10-'+engine+'-title'}>{names[engine].split(' – ')[0]}</h3>
        <span className={'p10-tag '+(isReady?'p10-tag--ok':'p10-tag--muted')}
          role="status">{statusText}</span>
      </div>
      <p className="p10-source-subtitle">{engine==='checkstyle'
        ?'Quy ước, định dạng và cấu trúc Java'
        :'Phát hiện dấu hiệu bảo mật Java'}</p>
    </div>
    <div className="p10-source-bottom">
      <div className="p10-source-meta">
        <span>{latest?latest.findingCount+' tín hiệu ở lần quét gần nhất':'Chưa có lượt quét'}</span>
        {config&&!config.ready&&<span className="p10-source-blocker">{config.reasonCode}</span>}
      </div>
      <button type="button" className="p10-primary p10-source-run"
        disabled={!isReady||running||scanRunning} onClick={()=>void scan()}>
        {running?'Đang quét…':'Chạy '+names[engine].split(' – ')[0]}
      </button>
    </div>
    {!isReady&&<p className="p10-source-hint">
      {javaCount===0&&isUuid(snapshot)
        ?'Snapshot này không có file Java.'
        :config?.reasonCode==='DISABLED'
          ?'Chưa bật trong backend. Mở hướng dẫn để cấu hình.'
          :config?.nextStep||'Kiểm tra kết nối backend và cấu hình engine.'}
    </p>}
    {error&&<p className="p10-source-feedback p10-source-feedback--error" role="alert">{error}</p>}
    {notice&&<p className="p10-source-feedback" role="status">{notice}</p>}
    <details className="p10-source-details">
      <summary>Chi tiết, cấu hình và lịch sử <span aria-hidden="true">⌄</span></summary>
      <div className="p10-source-detail-body">
        <p className="p10-source-explanation"><strong>Phạm vi phân tích (không phải lỗi):</strong> {config?.limitation||'Chưa có dữ liệu năng lực engine.'}</p>
        {!config?.ready&&<p className="p10-source-explanation">
          <strong>Cần làm:</strong> {config?.nextStep||'Kiểm tra backend.'}
          {config&&<small> Mã: {config.reasonCode}</small>}
        </p>}
        <label className="p10-source-history-label" htmlFor={'p10-'+engine+'-history'}>Lịch sử quét snapshot</label>
        <select id={'p10-'+engine+'-history'} value={runId} onChange={e=>setRunId(e.target.value)}>
          <option value="">Chưa có lượt được chọn</option>
          {history.filter(item=>item.snapshotId===snapshot).map(item=>
            <option key={item.id} value={item.id}>
              {new Date(item.createdAt).toLocaleString('vi-VN')} · {item.status} · {item.findingCount} tín hiệu
            </option>)}
        </select>
        {chosen&&<>
          {chosen.status!=='SUCCEEDED'&&chosen.failureReason&&<p className="p10-source-feedback p10-source-feedback--error" role="alert">
            <strong>Nguyên nhân thất bại:</strong> {errors[chosen.failureReason]||'Không thể phân tích báo cáo. Mã lỗi: '+chosen.failureReason}
          </p>}
          <div className="p10-source-run-meta">
            <strong>{chosen.status}</strong>
            <span>{chosen.findingCount} tín hiệu · {chosen.evidenceFiles}/{chosen.javaFiles} file xuất hiện trong báo cáo</span>
            <small>{chosen.engineVersion} · {chosen.failureReason||'Không ghi nhận lỗi worker'}</small>
          </div>
          <div className="p10-table-scroll"><table className="p10-table">
            <thead><tr><th>Quy tắc</th><th>Ưu tiên</th><th>File / dòng</th><th>Gợi ý</th></tr></thead>
            <tbody>{findings.slice(0,visibleCount).map(item=><tr key={item.id}>
              <td><strong>{item.ruleCode}</strong></td>
              <td>{item.priority}/5</td><td><code>{item.path}{item.lineNumber>0?':'+item.lineNumber:' (cấp file)'}</code></td>
              <td>{item.description}</td>
            </tr>)}
            {findings.length===0&&<tr><td colSpan={4}>
              Chưa có tín hiệu trong báo cáo; không chứng minh mã nguồn an toàn.
            </td></tr>}</tbody>
          </table></div>
          {visibleCount<findings.length&&<button type="button" className="p10-pmd-more"
            onClick={()=>setVisibleCount(count=>count+25)}>
            Xem thêm 25 cảnh báo · Đã hiện {Math.min(visibleCount,findings.length)}/{findings.length}
          </button>}
          <p className="p10-source-note">Số file được nêu trong báo cáo KHÔNG phải chứng nhận toàn bộ mã Java đã được phân tích.</p>
        </>}
      </div>
    </details>
  </section>
}
