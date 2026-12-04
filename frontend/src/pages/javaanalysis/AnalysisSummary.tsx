import type { JavaCoverage,JavaRun } from '../../features/javaanalysis/api/javaAnalysis'
import { projectActions,type ProjectContext } from './analysisViewModel'
import type { ScanIssue } from './useUnifiedJavaIssues'

type Props=ProjectContext&{run?:JavaRun;coverage?:JavaCoverage|null;issues?:ScanIssue[];
  onNavigate?:(href:string)=>void}
export function AnalysisSummary(p:Props){
  const c=p.coverage
  const actions=projectActions(p)
  const affected=new Set((p.issues??[]).map(issue=>issue.path)).size
  return <section className="p10-overview" aria-labelledby="p10-overview-title">
    <div className="p10-overview-heading">
      <div>
        <span className="micro-label">TÌNH TRẠNG ĐÁNH GIÁ DỰ ÁN</span>
        <h2 id="p10-overview-title">{p.run?'Kết quả từ lượt phân tích đã lưu':'Chưa có lượt phân tích được chọn'}</h2>
      </div>
      <span className={'p10-tag '+(c?.verification==='VERIFIED_LIMITED'?'p10-tag--ok':'p10-tag--warn')}>
        {c?.verification==='VERIFIED_LIMITED'?'Đã đối soát AST (giới hạn)':'Chưa xác minh đủ'}
      </span>
    </div>
    <div className="p10-summary-strip" aria-label="Chỉ số ngắn gọn">
      <div><strong>{c?c.scannedFiles:'—'}</strong><span>File Java đã quét (AST)</span></div>
      <div><strong>{affected}</strong><span>File có cảnh báo</span></div>
      <div><strong>{(p.issues??[]).length}</strong><span>Vấn đề cần xác minh</span></div>
      <div><strong>{c?c.skippedFiles:'—'}</strong><span>File Java chưa quét</span></div>
    </div>
    <div id="p10-actions" className="p10-next-action-compact">
      <strong>CẦN LÀM TIẾP</strong>
      <div>{actions.length>0?<>
        <span>{actions[0].title}</span>
        {actions[0].href&&<a href={actions[0].href} onClick={event=>{
          if(actions[0].href?.startsWith('#p10-')){
            event.preventDefault();p.onNavigate?.(actions[0].href)
          }
        }}>{actions[0].linkText||'Xem chi tiết'}</a>}
      </>:<span>Xem các vấn đề bên dưới và xác minh bằng kiểm thử.</span>}</div>
      {actions.length>1&&<details>
        <summary>Thêm {actions.length-1} lưu ý</summary>
        <ul>{actions.slice(1).map(action=><li key={action.id}>
          {action.title}{action.href&&<a href={action.href} onClick={event=>{
            if(action.href?.startsWith('#p10-')){
              event.preventDefault();p.onNavigate?.(action.href)
            }
          }}> · Xem</a>}</li>)}</ul>
      </details>}
    </div>
    <p className="p10-summary-scope">Số file quét thành công chỉ xác nhận phạm vi AST;
      các engine khác có báo cáo riêng. Không suy luận 0 cảnh báo là mã nguồn an toàn.</p>
  </section>
}
