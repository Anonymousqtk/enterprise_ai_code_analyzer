import { useState } from 'react'
import { findingSourceContext,type FindingSourceContext } from '../../features/javaanalysis/api/javaAnalysis'
import type { ScanIssue } from './useUnifiedJavaIssues'
import { remediationFor } from './remediationCatalog'

const severityLabel:Record<string,string>={
  CRITICAL:'Nghiêm trọng',HIGH:'Cao',MEDIUM:'Trung bình',LOW:'Thấp',INFO:'Thông tin'
}
export function RemediationIssue({issue,org,project}:{
  issue:ScanIssue;org:string;project:string
}){
  const [expanded,setExpanded]=useState(false)
  const [context,setContext]=useState<FindingSourceContext|null>(null)
  const [busy,setBusy]=useState(false)
  const [error,setError]=useState('')
  const [copyFeedback,setCopyFeedback]=useState('')
  const remediation=remediationFor(issue.ruleCode,issue.engine)
  const originalLine=context?.code.split('\n').find(value=>
    value.startsWith(issue.lineNumber+'  '))?.slice((issue.lineNumber+'  ').length)
  const canSuggestExactImport=issue.ruleCode==='JAVA_UNUSED_IMPORT'
    &&originalLine?.trim().startsWith('import ')&&originalLine.trim().endsWith(';')
  async function open(){
    if(expanded){setExpanded(false);return}
    setExpanded(true)
    if(context||busy||error)return
    setBusy(true)
    try{
      const result=await findingSourceContext(org,project,issue.engine,
        issue.runId,issue.findingId)
      setContext(result)
    }catch(e){setError(e instanceof Error?e.message:'Không lấy được đoạn mã nguồn.')}
    finally{setBusy(false)}
  }
  async function copyReviewPrompt(){
    if(!context)return
    const prompt=[
      'Yêu cầu rà soát và đề xuất sửa mã Java trong dự án hiện có.',
      'Không tự áp dụng thay đổi; trước hết kiểm tra ngữ cảnh đầy đủ và quy tắc coding hiện tại.',
      'Engine: '+issue.engine+'; rule: '+issue.ruleCode+'; độ ưu tiên: '+issue.severity,
      'File: '+issue.path+'; dòng: '+issue.lineNumber,
      'Nhận định: '+remediation.cause,
      'Hướng xử lý: '+remediation.steps.join(' / '),
      'Đoạn nguồn hiện tại (được giới hạn và có thể đã ẩn dữ liệu nhạy cảm):',
      context.code,
      'Hãy kiểm tra toàn bộ hàm/class và các nơi sử dụng; sau đó đề xuất unified diff cụ thể,',
      'giải thích ảnh hưởng logic, bảo mật, hiệu năng, các test cần bổ sung.',
      'Không điền hoặc suy đoán giá trị secret đã ẩn. Không xóa hành vi nếu chưa có test.'
    ].join('\n')
    try{
      await navigator.clipboard.writeText(prompt)
      setCopyFeedback('Đã sao chép yêu cầu; hãy kiểm tra nội dung trước khi đưa vào AI Agent.')
    }catch{
      setCopyFeedback('Không thể sao chép tự động. Hãy kiểm tra quyền clipboard của trình duyệt.')
    }
  }
  return <article className="p10-remediation-issue">
    <div className="p10-remediation-issue-top">
      <span className={'p10-remediation-severity p10-remediation-severity--'+issue.severity.toLowerCase()}>
        {severityLabel[issue.severity]||issue.severity}</span>
      <span className="p10-remediation-rule">{issue.ruleCode}</span>
      <span className="p10-remediation-engine">{issue.engine}</span>
      <span className="p10-remediation-line">Dòng {issue.lineNumber}</span>
    </div>
    <p className="p10-remediation-description">{issue.description}</p>
    <div className="p10-remediation-solution">
      <span>Hướng xử lý</span>
      <strong>{remediation.title}</strong>
      <button type="button" className="p10-remediation-toggle"
        aria-expanded={expanded} onClick={()=>void open()}>
        {expanded?'Thu gọn':'Xem cách sửa và mã nguồn'}
      </button>
    </div>
    {expanded&&<div className="p10-remediation-details">
      <div className="p10-remediation-columns">
        <div>
          <h4>Nguyên nhân cần xác minh</h4>
          <p>{remediation.cause}</p>
          <h4>Các bước xử lý</h4>
          <ol>{remediation.steps.map(step=><li key={step}>{step}</li>)}</ol>
          <p className="p10-remediation-check"><strong>Kiểm chứng:</strong> {remediation.check}</p>
        </div>
        <div>
          <h4>Đoạn code thực tế trong snapshot</h4>
          {busy?<p>Đang tải đoạn mã theo đúng vị trí finding…</p>:
            context?<><pre className="p10-code-preview"><code>{context.code}</code></pre>
              <small>File: {context.path} · dòng {context.startLine}–{context.endLine}
                {context.redacted?' · Đã ẩn dữ liệu có thể nhạy cảm':''}</small>
              <button type="button" className="p10-remediation-toggle"
                onClick={()=>void copyReviewPrompt()}>Sao chép yêu cầu sửa code cho AI Agent</button>
              {copyFeedback&&<p role="status" className="p10-source-feedback">{copyFeedback}</p>}</>:
            error?<p className="p10-source-feedback p10-source-feedback--error">{error}</p>:
            <p>Chưa có đoạn mã nguồn được xác minh.</p>}
        </div>
      </div>
      {canSuggestExactImport&&<div className="p10-remediation-exact">
        <h4>Đề xuất trực tiếp cho dòng nguồn đã chọn (chưa áp dụng)</h4>
        <pre className="p10-code-preview p10-code-preview--before"><code>{'- '+originalLine}</code></pre>
        <pre className="p10-code-preview p10-code-preview--after"><code>{'+ [Xóa riêng dòng import ở trên]'}</code></pre>
        <p>Chỉ xóa sau khi xác nhận import không được sử dụng qua type/symbol resolution;
          sau đó biên dịch và chạy kiểm thử.</p>
      </div>}
      {remediation.before&&remediation.after&&
        <div className="p10-remediation-example">
          <h4>Mẫu sửa minh họa (không phải bản vá tự động)</h4>
          <div className="p10-remediation-diff">
            <div><strong>Trước (mẫu lỗi)</strong>
              <pre className="p10-code-preview p10-code-preview--before"><code>{remediation.before}</code></pre></div>
            <div><strong>Sau (phương án tham khảo)</strong>
              <pre className="p10-code-preview p10-code-preview--after"><code>{remediation.after}</code></pre></div>
          </div>
        </div>}
      <p className="p10-remediation-warning">
        Đề xuất này cần kỹ sư đối chiếu dự án, classpath, transaction và các test liên quan trước khi áp dụng.
        Hệ thống chưa tự chỉnh sửa hoặc ghi đè source code.
      </p>
    </div>}
  </article>
}
