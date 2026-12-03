import { Icon } from '../../shared/components/Icon'
import type { Organization, Project } from '../../features/workspace/api/workspace'
import type { SourceSnapshot } from '../../features/ingestion/api/sources'
import type { Profile } from '../../features/policy/api/policies'
import type { SourceIndex } from '../../features/explorer/api/explorer'

type Props={
  orgs:Organization[];projects:Project[];sources:SourceSnapshot[];policies:Profile[];
  org:string;project:string;snapshot:string;profile:string;
  index:SourceIndex|null;indexLoading:boolean;loading:boolean;running:boolean;
  onOrg:(value:string)=>void;onProject:(value:string)=>void;
  onSnapshot:(value:string)=>void;onProfile:(value:string)=>void;
  onRun:()=>void;onReload:()=>void;onRetryOrgs:()=>void;
}
export function ProjectSetup(p:Props){
  const chosen=p.policies.find(item=>item.id===p.profile)
  const enabled=chosen?.rules.filter(rule=>rule.enabled).length??0
  const readyIndex=p.index?.snapshotId===p.snapshot?p.index:null
  const javaFiles=readyIndex?.languages.filter(lang=>lang.language==='Java')
    .reduce((sum,lang)=>sum+lang.files,0)??0
  const canRun=!!p.org&&!!p.project&&!!p.snapshot&&!!chosen&&!!readyIndex&&javaFiles>0&&enabled>0&&!p.running&&!p.loading
  return <section id="p10-setup" className="panel p10-setup" aria-labelledby="p10-setup-title">
    <div className="p10-section-head"><div>
      <span className="micro-label">01 / AUTHORIZED SOURCE & POLICY</span>
      <h2 id="p10-setup-title">Chọn dự án & chạy kiểm tra</h2>
      <p>Chọn theo tên, không cần nhớ UUID. Dữ liệu được lấy trực tiếp từ hệ thống.</p>
    </div><button type="button" className="p10-quiet" onClick={p.onReload}>
      <Icon name="refresh" size={15}/> Làm mới dữ liệu</button></div>
    <div className="p10-form-grid">
      <label>Tổ chức
        <select value={p.org} onChange={e=>p.onOrg(e.target.value)}>
          <option value="">Chọn tổ chức</option>
          {p.orgs.map(item=><option key={item.id} value={item.id}>{item.name}</option>)}
          {p.org&&!p.orgs.some(item=>item.id===p.org)&&<option value={p.org}>Tổ chức nhập thủ công</option>}
        </select>
      </label>
      <label>Dự án cần đánh giá
        <select value={p.project} onChange={e=>p.onProject(e.target.value)} disabled={!p.org}>
          <option value="">Chọn dự án</option>
          {p.projects.map(item=><option key={item.id} value={item.id}>{item.name}</option>)}
          {p.project&&!p.projects.some(item=>item.id===p.project)&&<option value={p.project}>Dự án nhập thủ công</option>}
        </select>
      </label>
      <label>Phiên bản mã nguồn (snapshot)
        <select value={p.snapshot} onChange={e=>p.onSnapshot(e.target.value)}
          disabled={!p.project||p.loading}>
          <option value="">Chọn mã nguồn</option>
          {p.sources.map(item=><option key={item.id} value={item.id}>
            {item.displayName} · {new Date(item.createdAt).toLocaleDateString('vi-VN')}
          </option>)}
        </select>
      </label>
      <label>Bộ quy tắc (policy)
        <select value={p.profile} onChange={e=>p.onProfile(e.target.value)}
          disabled={!p.project||p.loading}>
          <option value="">Chọn chính sách</option>
          {p.policies.map(item=><option key={item.id} value={item.id}>
            {item.name} · phiên bản {item.currentVersion}
          </option>)}
        </select>
      </label>
    </div>
    <div className="p10-setup-footer">
      <div className="p10-readiness">
        <span className={'p10-state-dot '+(p.index?'p10-state-dot--ok':'')}/>
        <div><strong>{p.indexLoading?'Đang kiểm tra chỉ mục…':readyIndex
          ?(javaFiles>0?'Đã lập chỉ mục file Java':'Snapshot không có file Java để quét')
          :'Chưa xác minh chỉ mục mã nguồn'}</strong>
          <small>{readyIndex
            ?readyIndex.fileCount+' file · '+readyIndex.languages.filter(lang=>lang.language==='Java')
              .reduce((sum,lang)=>sum+lang.files,0)+' file Java được nhận diện'
            :'Hãy lập chỉ mục tại Source Explorer (P07) nếu snapshot chưa sẵn sàng.'}
          </small>
          {chosen&&<small>{enabled}/{chosen.rules.length} quy tắc đang bật trong policy v{chosen.currentVersion}</small>}
        </div>
      </div>
      <button type="button" className="p10-primary" disabled={!canRun} onClick={p.onRun}>
        <Icon name={p.running?'clock':'scan'} size={18}/>
        {p.running?'Đang phân tích mã nguồn…':'Bắt đầu phân tích Java'}
      </button>
    </div>
    <details className="p10-advanced"><summary>Thiết lập nâng cao · Nhập UUID khi không tải được danh sách</summary>
      <div className="p10-form-grid">
        <label>Organization UUID<input value={p.org} onChange={e=>p.onOrg(e.target.value)}
          placeholder="Nhập mã tổ chức" spellCheck={false}/></label>
        <label>Project UUID<input value={p.project} onChange={e=>p.onProject(e.target.value)}
          placeholder="Nhập mã dự án" spellCheck={false}/></label>
      </div>
      <button type="button" className="p10-quiet" onClick={p.onRetryOrgs}>Thử tải lại tổ chức</button>
    </details>
  </section>
}
