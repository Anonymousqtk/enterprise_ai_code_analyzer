import { useState } from 'react'
import { ruleDisplayName } from './analysisViewModel'
import type { JavaFinding,JavaRun } from '../../features/javaanalysis/api/javaAnalysis'

type Props={run?:JavaRun;findings:JavaFinding[];loading:boolean}
const severityNames:Record<string,string>={
  CRITICAL:'Nghiêm trọng',HIGH:'Cao',MEDIUM:'Trung bình',LOW:'Thấp',INFO:'Thông tin'
}
export function FindingsReview({run,findings,loading}:Props){
  const [search,setSearch]=useState('')
  const [severity,setSeverity]=useState('all')
  const [rule,setRule]=useState('all')
  const rules=[...new Set(findings.map(f=>f.ruleCode))].sort()
  const visible=findings.filter(item=>
    (severity==='all'||item.severity===severity)
    &&(rule==='all'||item.ruleCode===rule)
    &&(item.path+' '+item.ruleCode+' '+item.description).toLowerCase().includes(search.toLowerCase()))
  return <section id="p10-findings" className="panel p10-findings" aria-labelledby="p10-findings-title">
    <div className="p10-section-head"><div>
      <span className="micro-label">04 / FINDINGS & REVIEW</span>
      <h2 id="p10-findings-title">Các dấu hiệu cần kiểm tra trong mã nguồn</h2>
      <p>Ưu tiên xác minh ngữ cảnh trước khi sửa. Findings là tín hiệu heuristic, chưa phải lỗ hổng đã được chứng minh.</p>
    </div><span className="p10-count">{run?.findingCount??0} tín hiệu</span></div>
    {!run?<div className="p10-empty">Chọn một lượt chạy để xem danh sách các tín hiệu.</div>:
      loading?<div className="p10-empty">Đang tải danh sách findings…</div>:
      findings.length===0?<div className="p10-safe-empty">
        <span className="p10-empty-mark">0</span>
        <div><h3>Chưa phát hiện dấu hiệu trong phạm vi đã chạy</h3>
          <p>Điều này <strong>không có nghĩa dự án không có lỗi</strong>. Hãy xem Coverage Verification để xác nhận file/rule nào thực sự được xử lý.</p>
          <a className="p10-action-link" href="#p10-evidence">Xem độ bao phủ phân tích →</a>
        </div>
      </div>:
      <>
        <div className="p10-finding-filters">
          <label>Tìm đường dẫn, mô tả
            <input type="search" value={search} onChange={e=>setSearch(e.target.value)}
              placeholder="Ví dụ: UserService.java"/>
          </label>
          <label>Mức độ
            <select value={severity} onChange={e=>setSeverity(e.target.value)}>
              <option value="all">Tất cả mức độ</option>
              {['CRITICAL','HIGH','MEDIUM','LOW','INFO'].map(item=><option key={item} value={item}>
                {severityNames[item]}</option>)}
            </select>
          </label>
          <label>Quy tắc
            <select value={rule} onChange={e=>setRule(e.target.value)}>
              <option value="all">Tất cả quy tắc</option>
              {rules.map(item=><option key={item} value={item}>{item}</option>)}
            </select>
          </label>
        </div>
        <div className="p10-findings-count">Hiển thị {visible.length} / {findings.length} tín hiệu</div>
        <div className="p10-finding-list">
          {visible.map((finding,i)=><article key={finding.id} className="p10-finding">
            <div className="p10-finding-index">{String(i+1).padStart(2,'0')}</div>
            <div className="p10-finding-body">
              <div className="p10-finding-title">
                <strong>{ruleDisplayName[finding.ruleCode]||finding.ruleCode}</strong>
                <span className="p10-tag p10-tag--warn">
                  {severityNames[finding.severity]||finding.severity}</span>
              </div>
              <p>{finding.description}</p>
              <code className="p10-filepath">{finding.path} · dòng {finding.lineNumber}</code>
              <div className="p10-finding-meta">Bằng chứng: {finding.evidenceKind}
                <span>Độ tin cậy: {finding.confidence}</span></div>
              <p className="p10-finding-tip">Cần đối chiếu ngữ cảnh tại dòng này trước khi thay đổi mã nguồn.</p>
            </div>
          </article>)}
          {visible.length===0&&<div className="p10-empty">Không tìm thấy findings phù hợp bộ lọc.</div>}
        </div>
      </>}
  </section>
}
