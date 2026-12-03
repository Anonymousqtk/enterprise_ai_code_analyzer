import { Icon } from '../../shared/components/Icon'
import type { JavaCoverage,JavaRun } from '../../features/javaanalysis/api/javaAnalysis'
import { projectActions,verificationLabel,type ProjectContext,type Action } from './analysisViewModel'

type Props=ProjectContext&{run?:JavaRun;coverage?:JavaCoverage|null}
function metric(label:string,value:string,description:string,kind:string){
  return <article className="p10-metric" key={label}>
    <span className="p10-metric-label">{label}<span className={'p10-metric-dot p10-metric-dot--'+kind}/></span>
    <strong>{value}</strong><small>{description}</small>
  </article>
}
function ActionRow({action,index}:{action:Action;index:number}){
  return <article className={'p10-action p10-action--'+action.level} key={action.id}>
    <span className={'p10-action-icon p10-action-icon--'+action.level}>
      {action.level==='high'?'!':action.level==='medium'?'·':'i'}
    </span>
    <div className="p10-action-content">
      <span className="p10-action-rank">ƯU TIÊN {index+1} · {action.level==='high'?'Cần xử lý':
        action.level==='medium'?'Cần xem':'Thông tin'}</span>
      <h3>{action.title}</h3>
      <p>{action.detail}</p>
      {action.href&&<a className="p10-action-link" href={action.href}>
        {action.linkText||'Xem chi tiết'} <Icon name="arrow" size={13}/></a>}
    </div>
  </article>
}
export function AnalysisSummary(p:Props){
  const actions=projectActions(p)
  const c=p.coverage
  const run=p.run
  const score=c&&c.expectedJavaFiles>0
    ?Math.round(100*c.scannedFiles/c.expectedJavaFiles):null
  const verdict=c?.verification||''
  const header=!run?'Chưa có lượt quét cho mã nguồn đã chọn':
    p.evidenceLoading?'Đang xác minh lượt phân tích…':
    verdict==='VERIFIED_LIMITED'?'Đã xác minh phạm vi kiểm tra Java hiện có':
    verdict==='INCOMPLETE'?'Còn file hoặc quy tắc chưa được xử lý':
    verdict==='UNVERIFIED'?'Chưa đủ bằng chứng cho lượt phân tích':
    'Đang kiểm tra tính đầy đủ của kết quả'
  return <section aria-labelledby="p10-overview-title" className="p10-overview">
    <div className={'p10-verdict p10-verdict--'+
      (verdict==='VERIFIED_LIMITED'?'ok':verdict==='INCOMPLETE'?'warning':'neutral')}>
      <div className="p10-verdict-main">
        <span className="p10-overline"><Icon name="activity" size={14}/> TÌNH TRẠNG ĐÁNH GIÁ DỰ ÁN</span>
        <h2 id="p10-overview-title">{header}</h2>
        <p>{run?'Đây là kết quả có bằng chứng từ lần quét đã lưu, không phải chứng nhận mã nguồn an toàn.'
          :'Chọn dự án, snapshot và policy để bắt đầu đánh giá.'}</p>
      </div>
      <div className="p10-verdict-aside">
        <span className="p10-verdict-chip">{verificationLabel(verdict)}</span>
        {c&&<div className="p10-verdict-progress" aria-label="File Java đã xử lý trong phạm vi hiện có">
          <strong>{score===null?'—':score+'%'}</strong>
          <span>File Java đã xử lý</span>
          <small>{c.scannedFiles}/{c.expectedJavaFiles} file · không phải tỷ lệ an toàn</small>
        </div>}
      </div>
    </div>
    <div className="p10-metrics" aria-label="Chỉ số phân tích thực tế">
      {metric('File trong snapshot',c?String(c.totalSnapshotFiles):'—',
        c?c.nonJavaFiles+' ngoài Java':'Chờ kết quả','blue')}
      {metric('Java đã xử lý',c?c.scannedFiles+'/'+c.expectedJavaFiles:'—',
        c?c.skippedFiles+' file bị bỏ qua':'Theo P07','teal')}
      {metric('Quy tắc đã chạy',c?c.executedRules+'/'+c.enabledRules:'—',
        c?c.unsupportedRules+' chưa hỗ trợ':'Theo policy P09','amber')}
      {metric('Tín hiệu cần xem',run?String(run.findingCount):'—',
        run?'Cần kiểm tra ngữ cảnh':'Chưa có lượt quét','purple')}
    </div>
    <div className="p10-next-actions" id="p10-actions">
      <div className="p10-action-head">
        <div><span className="micro-label">CẦN LÀM TIẾP</span><h2>Việc cần ưu tiên</h2></div>
        <span className="p10-action-count">{actions.length} mục</span>
      </div>
      {actions.length>0?<ActionRow action={actions[0]} index={0}/>:
        <p className="p10-safe-line">Không có việc phát sinh từ các dữ liệu đã tải. Kiểm tra phạm vi trước khi nghiệm thu.</p>}
      {actions.length>1&&<details className="p10-more-actions">
        <summary>Xem thêm {actions.length-1} việc và lưu ý</summary>
        <div className="p10-more-actions-list">
          {actions.slice(1).map((action,i)=><ActionRow key={action.id} action={action} index={i+1}/>)}
        </div>
      </details>}
    </div>
  </section>
}
