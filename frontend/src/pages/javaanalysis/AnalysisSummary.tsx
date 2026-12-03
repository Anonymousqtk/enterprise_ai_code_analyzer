import { Icon } from '../../shared/components/Icon'
import type { JavaCoverage,JavaRun } from '../../features/javaanalysis/api/javaAnalysis'
import { projectActions,verificationLabel,type ProjectContext } from './analysisViewModel'

type Props=ProjectContext&{run?:JavaRun;coverage?:JavaCoverage|null}
function metric(label:string,value:string,description:string,kind:string){
  return <article className="p10-metric" key={label}>
    <div className="p10-metric-label">{label}<span className={'p10-metric-dot p10-metric-dot--'+kind}/></div>
    <strong>{value}</strong><small>{description}</small>
  </article>
}
export function AnalysisSummary(p:Props){
  const actions=projectActions(p)
  const c=p.coverage
  const run=p.run
  const score=c&&c.expectedJavaFiles>0
    ?Math.round(100*c.scannedFiles/c.expectedJavaFiles):null
  const verdict=c?.verification||''
  const header=!run?'Chưa có kết quả phân tích cho mã nguồn này':
    p.evidenceLoading?'Đang đối soát kết quả phân tích…':
    verdict==='VERIFIED_LIMITED'?'Đã xác minh các bộ kiểm tra Java đang bật':
    verdict==='INCOMPLETE'?'Dự án còn hạng mục chưa được phân tích đầy đủ':
    verdict==='UNVERIFIED'?'Chưa đủ bằng chứng để xác nhận lượt phân tích':
    'Kết quả phân tích đang được xác minh'
  return <section aria-labelledby="p10-overview-title" className="p10-overview">
    <div className={'p10-verdict p10-verdict--'+(verdict==='VERIFIED_LIMITED'?'ok':verdict==='INCOMPLETE'?'warning':'neutral')}>
      <div className="p10-verdict-main">
        <span className="p10-overline"><Icon name="activity" size={15}/> TÌNH TRẠNG ĐÁNH GIÁ DỰ ÁN</span>
        <h2 id="p10-overview-title">{header}</h2>
        <p>{run
          ?'Kết quả dựa trên lượt chạy thực tế và bằng chứng đã lưu. Số findings không đại diện cho độ an toàn.'
          :'Chọn mã nguồn, chính sách và chạy phân tích để nhận báo cáo có thể đối soát.'}</p>
        {run&&<span className="p10-verdict-chip">{verificationLabel(verdict)}</span>}
      </div>
      {c&&<div className="p10-verdict-progress" aria-label="Tỷ lệ file Java đã được xử lý">
        <strong>{score===null?'—':score+'%'}</strong>
        <span>File Java được xử lý</span>
        <div className="p10-progress"><span style={{width:(score??0)+'%'}}/></div>
        <small>{c.scannedFiles}/{c.expectedJavaFiles} file Java</small>
      </div>}
    </div>
    <div className="p10-metrics" aria-label="Chỉ số phân tích thực tế">
      {metric('Tổng file snapshot',c?String(c.totalSnapshotFiles):'—',
        c?c.nonJavaFiles+' file ngoài phạm vi Java':'Chờ kết quả xác minh','blue')}
      {metric('File Java đã quét',c?c.scannedFiles+'/'+c.expectedJavaFiles:'—',
        c?c.skippedFiles+' file chưa xử lý':'Đối soát file theo P07','teal')}
      {metric('Quy tắc đã chạy',c?c.executedRules+'/'+c.enabledRules:'—',
        c?c.unsupportedRules+' rule chưa hỗ trợ':'Đối chiếu với Policy P09','amber')}
      {metric('Tín hiệu cần xem',run?String(run.findingCount):'—',
        run?'Cần xem ngữ cảnh, không phải lỗi chắc chắn':'Không có dữ liệu phân tích','purple')}
    </div>
    <div className="p10-action-head" id="p10-actions"><div>
      <span className="micro-label">CẦN LÀM TIẾP</span>
      <h2>Hướng dẫn xử lý theo kết quả hiện tại</h2>
      <p>Ưu tiên những việc còn thiếu để bạn biết chính xác cần làm gì với project.</p>
    </div><span className="p10-action-count">{actions.length} việc / lưu ý</span></div>
    <div className="p10-actions">
      {actions.map((action,i)=><article className="p10-action" key={action.id}>
        <span className={'p10-action-icon p10-action-icon--'+action.level}>
          {action.level==='high'?'!':action.level==='medium'?'·':'i'}
        </span>
        <div><span className="p10-action-rank">BƯỚC {String(i+1).padStart(2,'0')}
          {action.level==='high'?' · Cần xử lý':action.level==='medium'?' · Cần xem':' · Lưu ý'}</span>
          <h3>{action.title}</h3><p>{action.detail}</p>
          {action.href&&<a className="p10-action-link" href={action.href}>
            {action.linkText||'Xem chi tiết'} <Icon name="arrow" size={15}/></a>}
        </div>
      </article>)}
    </div>
  </section>
}
