import type { JavaRun } from '../../features/javaanalysis/api/javaAnalysis'
import type { SourceSnapshot } from '../../features/ingestion/api/sources'
type Props={runs:JavaRun[];selected:string;onSelect:(id:string)=>void;sources:SourceSnapshot[]}
export function HistoryPanel({runs,selected,onSelect,sources}:Props){
  return <section className="panel p10-history" aria-labelledby="p10-history-title">
    <div className="p10-section-head"><div><span className="micro-label">LỊCH SỬ / AUDIT</span>
      <h2 id="p10-history-title">Các lượt phân tích đã lưu</h2>
      <p>Chọn một lần chạy để xem báo cáo và bằng chứng đúng tại thời điểm đó.</p>
    </div><span className="p10-count">{runs.length} lượt gần nhất</span></div>
    {runs.length===0?<div className="p10-empty">Chưa có lượt phân tích trong dự án này.</div>
      :<div className="p10-history-scroll"><table className="p10-table">
      <thead><tr><th>Lượt chạy</th><th>Mã nguồn</th><th>Policy</th><th>Phạm vi</th><th>Tín hiệu</th><th>Chọn</th></tr></thead>
      <tbody>{runs.map(run=><tr key={run.id} className={selected===run.id?'p10-row-selected':''}>
        <td><strong>{new Date(run.createdAt).toLocaleString('vi-VN')}</strong>
          <small>{run.analyzerVersion}</small></td>
        <td>{sources.find(s=>s.id===run.snapshotId)?.displayName||run.snapshotId.slice(0,8)}</td>
        <td>v{run.policyVersion}</td>
        <td><span className={'p10-tag '+(run.status==='COMPLETE'?'p10-tag--ok':'p10-tag--warn')}>
          {run.status==='COMPLETE'?'Đã xử lý phạm vi':'Còn giới hạn'}</span>
          <small>{run.scannedFiles}/{run.javaFiles} file Java</small></td>
        <td><strong>{run.findingCount}</strong></td>
        <td><button type="button" className="p10-select-run"
          aria-pressed={selected===run.id} onClick={()=>onSelect(run.id)}>
          {selected===run.id?'Đang xem':'Xem báo cáo'}</button></td>
      </tr>)}</tbody></table></div>}
  </section>
}
