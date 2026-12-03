import { useState } from 'react'
import type { ScanIssue,EngineScanStatus } from './useUnifiedJavaIssues'
import { RemediationIssue } from './RemediationIssue'

type Props={
  org:string;project:string;issues:ScanIssue[];loading:boolean;
  engineStatuses:EngineScanStatus[];warning:string;hasRun:boolean
}
const rank:Record<string,number>={CRITICAL:0,HIGH:1,MEDIUM:2,LOW:3,INFO:4}
export function FindingsReview({org,project,issues,loading,engineStatuses,warning,hasRun}:Props){
  const [search,setSearch]=useState('')
  const [severity,setSeverity]=useState('all')
  const [engine,setEngine]=useState('all')
  const [focus,setFocus]=useState('actionable')
  const styleCount=issues.filter(item=>item.category==='style').length
  const visible=issues.filter(item=>
    (focus==='all'||focus==='style'&&item.category==='style'
      ||focus==='actionable'&&item.category!=='style')
    &&(severity==='all'||item.severity===severity)
    &&(engine==='all'||item.engine===engine)
    &&(item.path+' '+item.ruleCode+' '+item.description).toLowerCase()
      .includes(search.trim().toLowerCase()))
  const paths=new Map<string,ScanIssue[]>()
  visible.forEach(item=>{const set=paths.get(item.path)||[];set.push(item);paths.set(item.path,set)})
  const fileGroups=[...paths].map(([path,items])=>({
    path,items:items.sort((a,b)=>(rank[a.severity]??5)-(rank[b.severity]??5)
      ||a.lineNumber-b.lineNumber),
    priority:Math.min(...items.map(item=>rank[item.severity]??5))
  })).sort((a,b)=>a.priority-b.priority||b.items.length-a.items.length||a.path.localeCompare(b.path))
  const affected=new Set(issues.map(item=>item.path)).size
  return <section id="p10-findings" className="panel p10-remediation-board"
    aria-labelledby="p10-findings-title">
    <div className="p10-brief-heading">
      <div><span className="micro-label">KẾT QUẢ CẦN XỬ LÝ</span>
        <h2 id="p10-findings-title">File có vấn đề và cách khắc phục</h2>
        <p>Chỉ hiển thị file có cảnh báo. File quét không phát hiện vấn đề không nằm trong danh sách.</p>
      </div>
      <div className="p10-remediation-counter">
        <strong>{affected}</strong><span>file có cảnh báo</span>
        <strong>{issues.length}</strong><span>tín hiệu cần xác minh</span>
      </div>
    </div>
    {warning&&<div className="p10-remediation-warning" role="status">{warning}</div>}
    {engineStatuses.some(item=>item.status==='FAILED'||item.status==='TIMED_OUT'
      ||item.status==='HASH_MISMATCH')&&<p className="p10-remediation-warning">
      Có engine không chạy thành công hoặc báo cáo không khớp snapshot.
      Không coi kết quả hiện tại là báo cáo phân tích đầy đủ.
    </p>}
    {!hasRun&&issues.length===0?<div className="p10-brief-placeholder">
      Chưa có lượt quét. Chọn dự án và thực hiện phân tích để nhận danh sách vấn đề cần sửa.
    </div>:
    loading&&issues.length===0?<div className="p10-brief-placeholder">Đang lấy cảnh báo từ các engine…</div>:
    issues.length===0?<div className="p10-brief-placeholder">
      Chưa phát hiện cảnh báo trong phạm vi các engine đã chạy.
      Điều này <strong>không có nghĩa dự án không có lỗi</strong>; xem số lượng file và rule đã thực thi.
    </div>:
    <>
      <div className="p10-remediation-filters">
        <label>Loại vấn đề
          <select value={focus} onChange={event=>setFocus(event.target.value)}>
            <option value="actionable">Ưu tiên lỗi logic và bảo mật</option>
            <option value="all">Tất cả cảnh báo</option>
            <option value="style">Chỉ quy ước / định dạng</option>
          </select>
        </label>
        <label>Tìm file hoặc lỗi
          <input type="search" value={search} onChange={event=>setSearch(event.target.value)}
            placeholder="Tên file, rule hoặc nội dung cảnh báo"/>
        </label>
        <label>Mức ưu tiên
          <select value={severity} onChange={event=>setSeverity(event.target.value)}>
            <option value="all">Tất cả</option>
            <option value="CRITICAL">Nghiêm trọng</option>
            <option value="HIGH">Cao</option>
            <option value="MEDIUM">Trung bình</option>
            <option value="LOW">Thấp</option>
            <option value="INFO">Thông tin</option>
          </select>
        </label>
        <label>Engine
          <select value={engine} onChange={event=>setEngine(event.target.value)}>
            <option value="all">Tất cả engine</option>
            {['AST','PMD','Checkstyle','Semgrep'].map(item=>
              <option key={item} value={item}>{item}</option>)}
          </select>
        </label>
      </div>
      <p className="p10-remediation-filter-count">
        {fileGroups.length} file có vấn đề · {visible.length}/{issues.length} cảnh báo
        {focus==='actionable'&&styleCount>0&&<> · {styleCount} cảnh báo định dạng/import đang được ẩn để ưu tiên lỗi quan trọng</>}
      </p>
      <div className="p10-remediation-files">
        {fileGroups.map((group,i)=><details key={group.path}
          className="p10-remediation-file" open={i===0}>
          <summary>
            <span className="p10-remediation-file-name">{group.path}</span>
            <span className="p10-remediation-file-count">{group.items.length} vấn đề</span>
            <span className="p10-remediation-file-expand">Xem cách sửa</span>
          </summary>
          <div className="p10-remediation-file-issues">
            {group.items.map(item=><RemediationIssue key={item.id}
              issue={item} org={org} project={project}/>)}
          </div>
        </details>)}
        {fileGroups.length===0&&<div className="p10-brief-placeholder">
          Chưa có vấn đề thuộc nhóm đang chọn. Chọn “Tất cả cảnh báo” để xem cả lỗi định dạng/import.</div>}
      </div>
    </>}
    <details className="p10-remediation-provenance">
      <summary>Trạng thái nguồn phát hiện và giới hạn</summary>
      {engineStatuses.map(item=><div key={item.engine}>
        <strong>{item.engine}</strong> · {item.status}
        {item.time?' · '+new Date(item.time).toLocaleString('vi-VN'):''}
        {item.message?' — '+item.message:''}
      </div>)}
      <p>Các cảnh báo còn cần đánh giá ngữ cảnh. Trạng thái quét thành công
        không chứng minh không còn lỗ hổng bảo mật.</p>
    </details>
  </section>
}
