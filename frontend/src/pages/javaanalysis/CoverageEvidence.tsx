import type { JavaCoverage,JavaRun } from '../../features/javaanalysis/api/javaAnalysis'
import { fileStatusLabel,ruleDisplayName,verificationLabel } from './analysisViewModel'

type Props={run?:JavaRun;coverage:JavaCoverage|null;loading:boolean}
export function CoverageEvidence({run,coverage:c,loading}:Props){
  const missing=(c?.files??[]).filter(file=>file.status!=='SCANNED')
  const rules=(c?.rules??[]).filter(rule=>rule.status!=='EXECUTED'&&rule.status!=='DISABLED')
  return <section id="p10-evidence" className="panel p10-coverage-brief"
    aria-labelledby="p10-evidence-title">
    <div className="p10-brief-heading">
      <div><h2 id="p10-evidence-title">Độ bao phủ mã Java</h2>
        <p>File đã quét thành công chỉ hiển thị bằng số lượng. Danh sách dưới đây chỉ có mục chưa hoàn tất.</p></div>
      {c&&<span className={'p10-tag '+(c.verification==='VERIFIED_LIMITED'?'p10-tag--ok':'p10-tag--warn')}>
        {verificationLabel(c.verification)}</span>}
    </div>
    {!run?<p className="p10-brief-placeholder">Chưa có lượt phân tích được chọn.</p>:
      loading?<p className="p10-brief-placeholder">Đang kiểm tra độ bao phủ…</p>:
      !c?<p className="p10-brief-placeholder">Không tải được dữ liệu xác minh, chưa thể kết luận kết quả.</p>:
      <>
        <div className="p10-brief-stats" aria-label="Số file Java đã quét và vấn đề cần xử lý">
          <div><strong>{c.scannedFiles}<small>/{c.expectedJavaFiles}</small></strong><span>File Java đã quét</span></div>
          <div><strong>{c.skippedFiles}</strong><span>File Java chưa quét</span></div>
          <div><strong>{c.executedRules}<small>/{c.enabledRules}</small></strong><span>Quy tắc đã chạy</span></div>
        </div>
        {(missing.length>0||rules.length>0)&&<div className="p10-coverage-attention">
          <h3>Cần khắc phục để hoàn tất phạm vi</h3>
          {missing.map(file=><div className="p10-coverage-issue" key={file.path}>
            <code>{file.path}</code>
            <span>{fileStatusLabel[file.status]||file.status}</span>
          </div>)}
          {rules.map(rule=><div className="p10-coverage-issue" key={rule.ruleCode}>
            <span>{ruleDisplayName[rule.ruleCode]||rule.ruleCode}</span>
            <span>Chưa thực thi: {rule.status}</span>
          </div>)}
        </div>}
        <details className="p10-brief-details">
          <summary>Kiểm toán và giới hạn kỹ thuật</summary>
          <p>{c.nonJavaFiles} file ngoài phạm vi Java (không được tính là đã phân tích).</p>
          <ul>{c.limitations.map((item,i)=><li key={i}>{item}</li>)}</ul>
          <dl className="p10-audit">
            <div><dt>Run ID</dt><dd><code>{run.id}</code></dd></div>
            <div><dt>Snapshot SHA-256</dt><dd><code>{run.sourceSha256}</code></dd></div>
            <div><dt>Engine</dt><dd>{run.analyzerVersion}</dd></div>
            <div><dt>Policy</dt><dd>v{run.policyVersion}</dd></div>
          </dl>
        </details>
      </>}
  </section>
}
