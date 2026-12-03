import { useState } from 'react'
import type { JavaCoverage, JavaRun } from '../../features/javaanalysis/api/javaAnalysis'
import { fileStatusLabel,ruleStatusLabel,ruleDisplayName,verificationLabel } from './analysisViewModel'

type Props={run?:JavaRun;coverage:JavaCoverage|null;loading:boolean}
const short=(value:string)=>value.length>95?value.slice(0,40)+'…'+value.slice(-48):value
export function CoverageEvidence({run,coverage:c,loading}:Props){
  const [filter,setFilter]=useState('all')
  const [query,setQuery]=useState('')
  const files=(c?.files??[]).filter(item=>
    (filter==='all'||filter==='missing'&&item.status!=='SCANNED'
      ||filter==='scanned'&&item.status==='SCANNED')
    && item.path.toLowerCase().includes(query.toLowerCase()))
  return <section id="p10-evidence" className="panel p10-evidence" aria-labelledby="p10-evidence-title">
    <div className="p10-section-head"><div>
      <span className="micro-label">03 / COVERAGE VERIFICATION</span>
      <h2 id="p10-evidence-title">Đã quét file và quy tắc nào?</h2>
      <p>Đối soát với danh sách file P07 và phiên bản policy P09. Xem nguyên nhân của từng mục chưa hoàn tất.</p>
    </div>{c&&<span className={'p10-tag '+(c.verification==='VERIFIED_LIMITED'?'p10-tag--ok':'p10-tag--warn')}>
      {verificationLabel(c.verification)}</span>}</div>
    {!run?<div className="p10-empty">Hãy chọn một lượt phân tích để xem bằng chứng theo từng file.</div>:
      loading?<div className="p10-empty">Đang tải và xác minh bằng chứng…</div>:
      !c?<div className="p10-empty">Chưa tải được bằng chứng. Kiểm tra kết nối hoặc chọn lượt chạy khác.</div>:
      <>
        <div className="p10-evidence-stats">
          <div><strong>{c.scannedFiles}</strong><span>File Java đã quét</span></div>
          <div><strong>{c.skippedFiles}</strong><span>File Java bỏ qua</span></div>
          <div><strong>{c.nonJavaFiles}</strong><span>File ngoài Java</span></div>
          <div><strong>{c.unsupportedRules}</strong><span>Rule chưa hỗ trợ</span></div>
        </div>
        <div className="p10-two-panels">
          <div className="p10-inner">
            <div className="p10-inner-head"><h3>Danh sách file Java</h3>
              <span className="p10-count">{files.length}/{c.files.length} file</span></div>
            <div className="p10-search"><label htmlFor="p10-file-filter">Lọc theo trạng thái</label>
              <select id="p10-file-filter" value={filter} onChange={e=>setFilter(e.target.value)}>
                <option value="all">Tất cả file</option><option value="missing">Chưa quét / bị bỏ qua</option>
                <option value="scanned">Đã quét</option>
              </select>
              <label htmlFor="p10-file-search">Tìm file</label>
              <input id="p10-file-search" type="search" value={query}
                onChange={e=>setQuery(e.target.value)} placeholder="Tên file hoặc thư mục…"/>
            </div>
            <div className="p10-table-scroll"><table className="p10-table p10-detail-table">
              <thead><tr><th>File Java</th><th>Trạng thái</th></tr></thead>
              <tbody>{files.map(item=><tr key={item.path}>
                <td><code title={item.path}>{short(item.path)}</code></td>
                <td><span className={'p10-tag '+(item.status==='SCANNED'?'p10-tag--ok':'p10-tag--warn')}>
                  {fileStatusLabel[item.status]||item.status}</span></td>
              </tr>)}{files.length===0&&<tr><td colSpan={2}>
                {c.expectedJavaFiles===0?'Snapshot chưa có file Java.':'Không có file nào khớp bộ lọc.'}
              </td></tr>}</tbody>
            </table></div>
          </div>
          <div className="p10-inner">
            <div className="p10-inner-head"><h3>Quy tắc trong policy</h3>
              <span className="p10-count">{c.executedRules}/{c.enabledRules} đã chạy</span></div>
            <div className="p10-rule-list">
              {c.rules.map(item=><div className="p10-rule-row" key={item.ruleCode}>
                <div><strong>{ruleDisplayName[item.ruleCode]||item.ruleCode}</strong>
                  <small><code>{item.ruleCode}</code> · v{item.ruleVersion}</small></div>
                <span className={'p10-tag '+(item.status==='EXECUTED'?'p10-tag--ok':
                  item.status==='DISABLED'?'p10-tag--muted':'p10-tag--warn')}>
                  {item.status==='EXECUTED'&&run.analyzerVersion.startsWith('p10-ast-')
                    ?'Đã chạy kiểm tra AST':ruleStatusLabel[item.status]||item.status}</span>
              </div>)}
              {c.rules.length===0&&<p>Không có dữ liệu phiên bản rule.</p>}
            </div>
            {c.unsupportedRules>0&&<a href="#policies" className="p10-action-link">
              Mở Policy Center để xem các rule chưa hỗ trợ →</a>}
          </div>
        </div>
        <details className="p10-limitations" open={c.verification!=='VERIFIED_LIMITED'?true:undefined}>
          <summary>Giới hạn phân tích và lý do chưa hoàn tất ({c.limitations.length})</summary>
          <ul>{c.limitations.map((item,i)=><li key={i}>{item}</li>)}</ul>
        </details>
        <details className="p10-advanced">
          <summary>Thông tin kỹ thuật để kiểm toán</summary>
          <dl className="p10-audit">
            <div><dt>Run ID</dt><dd><code>{run.id}</code></dd></div>
            <div><dt>Snapshot SHA-256</dt><dd><code>{run.sourceSha256}</code></dd></div>
            <div><dt>Analyzer</dt><dd><code>{run.analyzerVersion}</code></dd></div>
            <div><dt>Policy revision</dt><dd>v{run.policyVersion} · <code>{run.policyProfileId}</code></dd></div>
            <div><dt>Trạng thái gốc</dt><dd>{run.status}</dd></div>
          </dl>
        </details>
      </>}
  </section>
}
